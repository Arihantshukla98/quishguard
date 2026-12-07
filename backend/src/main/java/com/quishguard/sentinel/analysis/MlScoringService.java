package com.quishguard.sentinel.analysis;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import smile.classification.RandomForest;
import smile.data.DataFrame;
import smile.data.Tuple;
import smile.data.formula.Formula;
import smile.data.type.DataTypes;
import smile.data.type.StructField;
import smile.data.type.StructType;
import smile.data.vector.BaseVector;
import smile.data.vector.DoubleVector;
import smile.data.vector.IntVector;

import java.io.*;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * ML scoring service — Smile 3.0.1 Random Forest on 13 URL lexical features.
 * Paper Section V: ML layer contributes 30% to final combined score.
 * Model serialized to disk on first run, deserialized on subsequent starts.
 */
@Service
public class MlScoringService {

    private static final Logger log = LoggerFactory.getLogger(MlScoringService.class);

    @Value("${model.path:models/url_classifier.model}")
    private String modelPath;

    @Value("${model.retrain-if-missing:true}")
    private boolean retrainIfMissing;

    private RandomForest model;
    private StructType schema;

    /**
     * 13 URL lexical features — as specified in paper Section V.
     */
    public record UrlFeatureVector(
        int urlLength,
        int domainLength,
        int pathLength,
        int numDots,
        int numHyphens,
        int numDigits,
        int hasIp,
        int hasHttps,
        double tldRiskScore,
        double entropy,
        int hasPhishingKeyword,
        int subdomainDepth,
        double digitRatio
    ) {
        public double[] toArray() {
            return new double[]{
                urlLength, domainLength, pathLength, numDots, numHyphens,
                numDigits, hasIp, hasHttps, tldRiskScore, entropy,
                hasPhishingKeyword, subdomainDepth, digitRatio
            };
        }
    }

    @PostConstruct
    public void initialize() {
        // Build schema once
        schema = new StructType(
            new StructField("f0",  DataTypes.DoubleType),
            new StructField("f1",  DataTypes.DoubleType),
            new StructField("f2",  DataTypes.DoubleType),
            new StructField("f3",  DataTypes.DoubleType),
            new StructField("f4",  DataTypes.DoubleType),
            new StructField("f5",  DataTypes.DoubleType),
            new StructField("f6",  DataTypes.DoubleType),
            new StructField("f7",  DataTypes.DoubleType),
            new StructField("f8",  DataTypes.DoubleType),
            new StructField("f9",  DataTypes.DoubleType),
            new StructField("f10", DataTypes.DoubleType),
            new StructField("f11", DataTypes.DoubleType),
            new StructField("f12", DataTypes.DoubleType)
        );

        Path path = Path.of(modelPath);
        if (Files.exists(path)) {
            try {
                log.info("Loading serialized ML model from {}", modelPath);
                try (ObjectInputStream ois = new ObjectInputStream(
                        new FileInputStream(path.toFile()))) {
                    model = (RandomForest) ois.readObject();
                    log.info("ML model loaded successfully");
                }
            } catch (Exception e) {
                log.warn("Failed to load model, retraining: {}", e.getMessage());
                trainAndSave();
            }
        } else if (retrainIfMissing) {
            log.info("ML model not found at {}, training new model...", modelPath);
            trainAndSave();
        }
    }

    /**
     * Predict phishing probability for a URL (0.0–1.0).
     * Uses Smile 3.x Tuple-based prediction API.
     */
    public double predictPhishingProbability(String url) {
        if (model == null) return 0.5;

        try {
            UrlFeatureVector features = extractFeatures(url);
            double[] featureArray = features.toArray();

            // Build a single Tuple from the feature vector — Smile 3.x API
            Tuple tuple = Tuple.of(featureArray, schema);

            double[] probs = new double[2];
            model.predict(tuple, probs);

            return probs[1];  // Probability of class 1 (malicious)
        } catch (Exception e) {
            log.debug("ML prediction failed for {}: {}", url, e.getMessage());
            return 0.0;
        }
    }

    /**
     * Extract 13 URL lexical features from URL string.
     */
    public UrlFeatureVector extractFeatures(String urlString) {
        String host = "";
        String path = "";
        String tld = "";
        boolean isHttps = false;

        try {
            URI uri = URI.create(urlString);
            host = uri.getHost() != null ? uri.getHost().toLowerCase() : "";
            path = uri.getPath() != null ? uri.getPath().toLowerCase() : "";
            isHttps = "https".equals(uri.getScheme());

            String[] hostParts = host.split("\\.");
            tld = hostParts.length > 0 ? "." + hostParts[hostParts.length - 1] : "";
        } catch (Exception ignored) {}

        int urlLength = urlString.length();
        int domainLength = host.length();
        int pathLength = path.length();
        int numDots = (int) urlString.chars().filter(c -> c == '.').count();
        int numHyphens = (int) host.chars().filter(c -> c == '-').count();
        int numDigits = (int) urlString.chars().filter(Character::isDigit).count();
        int hasIp = host.matches("\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}") ? 1 : 0;
        int hasHttps = isHttps ? 1 : 0;
        double tldRiskScore = computeTldRisk(tld);
        double entropy = StaticAnalysisService.shannonEntropy(host);
        int hasPhishingKeyword = containsPhishingKeyword(path) ? 1 : 0;
        int subdomainDepth = Math.max(0, host.split("\\.").length - 2);
        double digitRatio = host.isEmpty() ? 0 :
            (double) host.chars().filter(Character::isDigit).count() / host.length();

        return new UrlFeatureVector(
            urlLength, domainLength, pathLength, numDots, numHyphens, numDigits,
            hasIp, hasHttps, tldRiskScore, entropy, hasPhishingKeyword,
            subdomainDepth, digitRatio
        );
    }

    private double computeTldRisk(String tld) {
        return switch (tld) {
            case ".xyz", ".tk", ".top", ".club", ".gq", ".ml", ".cf", ".ga",
                 ".work", ".link", ".buzz", ".icu" -> 0.9;
            case ".info", ".biz", ".mobi", ".name" -> 0.5;
            case ".com", ".org", ".net", ".edu", ".gov" -> 0.1;
            default -> 0.3;
        };
    }

    private boolean containsPhishingKeyword(String path) {
        Set<String> keywords = Set.of(
            "login", "verify", "secure", "account", "update", "banking", "signin",
            "password", "credential", "confirm", "authenticate", "reset", "webscr"
        );
        return keywords.stream().anyMatch(path::contains);
    }

    /**
     * Train Random Forest on synthetic dataset and save to disk.
     * Uses Smile 3.x Properties-based API.
     */
    private void trainAndSave() {
        try {
            log.info("Generating training data (2000 samples)...");
            Random rng = new Random(42);

            int n = 2000;
            double[][] X = new double[n][13];
            int[] y = new int[n];

            for (int i = 0; i < n; i++) {
                if (i < 500) {
                    X[i] = new double[]{
                        20 + rng.nextInt(40), 8 + rng.nextInt(15), rng.nextInt(20),
                        2 + rng.nextInt(2), 0, rng.nextInt(3),
                        0, 1, 0.1, 2.2 + rng.nextDouble() * 0.6,
                        0, 0, 0.0
                    };
                    y[i] = 0;
                } else if (i < 1000) {
                    X[i] = new double[]{
                        100 + rng.nextInt(150), 20 + rng.nextInt(30), 30 + rng.nextInt(50),
                        5 + rng.nextInt(5), 2 + rng.nextInt(3), 5 + rng.nextInt(10),
                        rng.nextBoolean() ? 1 : 0, rng.nextBoolean() ? 1 : 0,
                        0.7 + rng.nextDouble() * 0.2,
                        3.5 + rng.nextDouble() * 1.0,
                        1, 2 + rng.nextInt(3), 0.2 + rng.nextDouble() * 0.3
                    };
                    y[i] = 1;
                } else {
                    boolean malicious = rng.nextBoolean();
                    X[i] = new double[]{
                        30 + rng.nextInt(120), 5 + rng.nextInt(30), rng.nextInt(60),
                        rng.nextInt(8), rng.nextInt(4), rng.nextInt(8),
                        malicious ? (rng.nextInt(3) == 0 ? 1 : 0) : 0,
                        malicious ? (rng.nextBoolean() ? 1 : 0) : 1,
                        malicious ? 0.4 + rng.nextDouble() * 0.5 : 0.1 + rng.nextDouble() * 0.3,
                        malicious ? 2.8 + rng.nextDouble() * 1.5 : 2.0 + rng.nextDouble() * 1.0,
                        malicious ? rng.nextInt(2) : 0,
                        rng.nextInt(4),
                        rng.nextDouble() * 0.2
                    };
                    y[i] = malicious ? 1 : 0;
                }
            }

            // Build training schema WITH label column
            StructType trainSchema = new StructType(
                new StructField("f0",  DataTypes.DoubleType),
                new StructField("f1",  DataTypes.DoubleType),
                new StructField("f2",  DataTypes.DoubleType),
                new StructField("f3",  DataTypes.DoubleType),
                new StructField("f4",  DataTypes.DoubleType),
                new StructField("f5",  DataTypes.DoubleType),
                new StructField("f6",  DataTypes.DoubleType),
                new StructField("f7",  DataTypes.DoubleType),
                new StructField("f8",  DataTypes.DoubleType),
                new StructField("f9",  DataTypes.DoubleType),
                new StructField("f10", DataTypes.DoubleType),
                new StructField("f11", DataTypes.DoubleType),
                new StructField("f12", DataTypes.DoubleType),
                new StructField("label", DataTypes.IntegerType)
            );

            // Build column arrays
            double[][] cols = new double[13][n];
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < 13; j++) {
                    cols[j][i] = X[i][j];
                }
            }

            BaseVector<?, ?, ?>[] vectors = new BaseVector[14];
            for (int j = 0; j < 13; j++) {
                vectors[j] = DoubleVector.of("f" + j, cols[j]);
            }
            vectors[13] = IntVector.of("label", y);

            DataFrame df = DataFrame.of(vectors);
            Formula formula = Formula.lhs("label");

            // Train Random Forest using Smile 3.x Properties API
            log.info("Training Random Forest (100 trees) using Smile 3.x API...");
            Properties props = new Properties();
            props.setProperty("smile.random.forest.trees", "100");
            props.setProperty("smile.random.forest.max.depth", "20");
            props.setProperty("smile.random.forest.node.size", "5");
            model = RandomForest.fit(formula, df, props);

            log.info("Training complete. Saving model to {}...", modelPath);

            Path path = Path.of(modelPath);
            Files.createDirectories(path.getParent());
            try (ObjectOutputStream oos = new ObjectOutputStream(
                    new FileOutputStream(path.toFile()))) {
                oos.writeObject(model);
            }
            log.info("ML model saved successfully");

        } catch (Exception e) {
            log.error("Failed to train ML model: {}", e.getMessage(), e);
        }
    }
}
