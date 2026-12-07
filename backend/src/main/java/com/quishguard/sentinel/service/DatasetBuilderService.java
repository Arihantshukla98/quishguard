package com.quishguard.sentinel.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.quishguard.sentinel.dto.DatasetStatsDto;
import com.quishguard.sentinel.entity.QuishDbDatasetEntity;
import com.quishguard.sentinel.repository.QuishDbDatasetRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Dataset builder service — QuishDB construction.
 * Major paper contribution: first dedicated quishing QR image dataset.
 *
 * 1. Fetch phishing URLs from PhishTank
 * 2. Generate QR PNG for each → save to dataset/malicious/{uuid}.png
 * 3. Generate QR PNG for 200 benign URLs → save to dataset/benign/{uuid}.png
 * 4. Store metadata in quishdb_dataset table
 */
@Service
public class DatasetBuilderService {

    private static final Logger log = LoggerFactory.getLogger(DatasetBuilderService.class);

    @Value("${dataset.output-path:dataset/}")
    private String outputPath;

    @Value("${dataset.phishtank-url:https://data.phishtank.com/data/online-valid.json}")
    private String phishtankUrl;

    private final QuishDbDatasetRepository datasetRepository;
    private final WebClient.Builder webClientBuilder;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final List<String> BENIGN_DOMAINS = List.of(
        "https://google.com", "https://github.com", "https://amazon.com",
        "https://microsoft.com", "https://apple.com", "https://stackoverflow.com",
        "https://wikipedia.org", "https://youtube.com", "https://reddit.com",
        "https://linkedin.com", "https://twitter.com", "https://instagram.com",
        "https://facebook.com", "https://netflix.com", "https://spotify.com",
        "https://dropbox.com", "https://slack.com", "https://zoom.us",
        "https://notion.so", "https://figma.com", "https://vercel.com",
        "https://cloudflare.com", "https://stripe.com", "https://shopify.com",
        "https://wordpress.org", "https://mozilla.org", "https://apache.org",
        "https://oracle.com", "https://ibm.com", "https://salesforce.com",
        "https://adobe.com", "https://cisco.com", "https://intel.com",
        "https://nvidia.com", "https://amd.com", "https://qualcomm.com",
        "https://samsung.com", "https://sony.com", "https://lg.com",
        "https://dell.com", "https://hp.com", "https://lenovo.com",
        "https://bbc.com", "https://cnn.com", "https://reuters.com",
        "https://nytimes.com", "https://theguardian.com", "https://medium.com",
        "https://substack.com", "https://mailchimp.com", "https://hubspot.com",
        "https://zendesk.com", "https://freshworks.com", "https://atlassian.com",
        "https://jira.atlassian.com", "https://trello.com", "https://asana.com",
        "https://basecamp.com", "https://clickup.com", "https://monday.com",
        "https://airtable.com", "https://zapier.com", "https://twilio.com",
        "https://sendgrid.com", "https://segment.com", "https://mixpanel.com",
        "https://amplitude.com", "https://datadog.com", "https://newrelic.com",
        "https://splunk.com", "https://elastic.co", "https://mongodb.com",
        "https://postgresql.org", "https://mysql.com", "https://redis.io",
        "https://kafka.apache.org", "https://kubernetes.io", "https://docker.com",
        "https://aws.amazon.com", "https://azure.microsoft.com", "https://cloud.google.com",
        "https://digitalocean.com", "https://linode.com", "https://vultr.com",
        "https://heroku.com", "https://railway.app", "https://render.com",
        "https://netlify.com", "https://github.com", "https://gitlab.com",
        "https://bitbucket.org", "https://circleci.com", "https://travis-ci.org",
        "https://jenkins.io", "https://ansible.com", "https://terraform.io",
        "https://hashicorp.com", "https://packer.io", "https://vault.io",
        "https://consul.io", "https://nomad.io", "https://waypoint.io",
        "https://openai.com", "https://anthropic.com", "https://huggingface.co",
        "https://pytorch.org", "https://tensorflow.org", "https://scikit-learn.org",
        "https://numpy.org", "https://scipy.org", "https://pandas.pydata.org",
        "https://matplotlib.org", "https://seaborn.pydata.org", "https://plotly.com",
        "https://jupyter.org", "https://anaconda.com", "https://conda.io",
        "https://pypi.org", "https://npmjs.com", "https://rubygems.org",
        "https://maven.apache.org", "https://gradle.org", "https://spring.io",
        "https://hibernate.org", "https://baeldung.com", "https://dzone.com",
        "https://infoq.com", "https://hackernews.com", "https://producthunt.com",
        "https://techcrunch.com", "https://wired.com", "https://arstechnica.com",
        "https://theverge.com", "https://engadget.com", "https://gizmodo.com",
        "https://venturebeat.com", "https://zdnet.com", "https://computerworld.com",
        "https://pcmag.com", "https://tomsguide.com", "https://digitaltrends.com",
        "https://howtogeek.com", "https://makeuseof.com", "https://lifehacker.com",
        "https://lifewire.com", "https://thoughtco.com", "https://britannica.com",
        "https://dictionary.com", "https://merriam-webster.com", "https://cambridge.org",
        "https://oxford.com", "https://khanacademy.org", "https://coursera.org",
        "https://edx.org", "https://udemy.com", "https://pluralsight.com",
        "https://linkedin.com/learning", "https://skillshare.com", "https://masterclass.com",
        "https://mit.edu", "https://stanford.edu", "https://harvard.edu",
        "https://berkely.edu", "https://cambridge.ac.uk", "https://ox.ac.uk",
        "https://nih.gov", "https://cdc.gov", "https://who.int",
        "https://nasa.gov", "https://noaa.gov", "https://usgs.gov",
        "https://census.gov", "https://bls.gov", "https://irs.gov",
        "https://ssa.gov", "https://medicare.gov", "https://whitehouse.gov",
        "https://congress.gov", "https://supremecourt.gov", "https://courts.gov",
        "https://ftc.gov", "https://fcc.gov", "https://sec.gov",
        "https://fdic.gov", "https://federalreserve.gov", "https://treasury.gov",
        "https://dhs.gov", "https://state.gov", "https://defense.gov",
        "https://army.mil", "https://navy.mil", "https://airforce.mil",
        "https://un.org", "https://europa.eu", "https://worldbank.org",
        "https://imf.org", "https://wto.org", "https://nato.int",
        "https://red.cross.org", "https://msf.org", "https://unicef.org",
        "https://oxfam.org", "https://savethechildren.org", "https://care.org"
    );

    public DatasetBuilderService(QuishDbDatasetRepository datasetRepository,
                                  WebClient.Builder webClientBuilder) {
        this.datasetRepository = datasetRepository;
        this.webClientBuilder = webClientBuilder;
    }

    @Async("taskExecutor")
    public void buildDatasetAsync() {
        long start = System.currentTimeMillis();

        try {
            Path maliciousDir = Path.of(outputPath, "malicious");
            Path benignDir = Path.of(outputPath, "benign");
            Files.createDirectories(maliciousDir);
            Files.createDirectories(benignDir);

            // 1. Fetch PhishTank phishing URLs
            int maliciousCount = 0;
            try {
                String json = webClientBuilder.build()
                    .get()
                    .uri(phishtankUrl)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(java.time.Duration.ofSeconds(30))
                    .block();

                if (json != null) {
                    JsonNode root = objectMapper.readTree(json);
                    if (root.isArray()) {
                        int count = 0;
                        for (JsonNode entry : root) {
                            if (count >= 500) break;
                            String phishUrl = entry.path("url").asText();
                            if (phishUrl.isEmpty()) continue;

                            String filename = UUID.randomUUID() + ".png";
                            Path filePath = maliciousDir.resolve(filename);

                            if (generateQrCode(phishUrl, filePath)) {
                                datasetRepository.save(QuishDbDatasetEntity.builder()
                                    .imageFilename("malicious/" + filename)
                                    .decodedUrl(phishUrl)
                                    .label(1)
                                    .source("phishtank")
                                    .createdAt(LocalDateTime.now())
                                    .build());
                                maliciousCount++;
                                count++;
                            }
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("PhishTank fetch failed: {}", e.getMessage());
            }

            // 2. Generate benign QR codes
            int benignCount = 0;
            for (String url : BENIGN_DOMAINS) {
                if (benignCount >= 200) break;
                String filename = UUID.randomUUID() + ".png";
                Path filePath = benignDir.resolve(filename);

                if (generateQrCode(url, filePath)) {
                    datasetRepository.save(QuishDbDatasetEntity.builder()
                        .imageFilename("benign/" + filename)
                        .decodedUrl(url)
                        .label(0)
                        .source("known_safe")
                        .createdAt(LocalDateTime.now())
                        .build());
                    benignCount++;
                }
            }

            long elapsed = System.currentTimeMillis() - start;
            log.info("QuishDB built: {} malicious + {} benign in {}ms",
                maliciousCount, benignCount, elapsed);

        } catch (Exception e) {
            log.error("Dataset build failed: {}", e.getMessage(), e);
        }
    }

    private boolean generateQrCode(String url, Path outputPath) {
        try {
            MultiFormatWriter writer = new MultiFormatWriter();
            BitMatrix matrix = writer.encode(url, BarcodeFormat.QR_CODE, 300, 300);
            MatrixToImageWriter.writeToPath(matrix, "PNG", outputPath);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public DatasetStatsDto getStats() {
        long malicious = datasetRepository.countByLabel(1);
        long benign = datasetRepository.countByLabel(0);
        return new DatasetStatsDto(malicious, benign, malicious + benign, 0L, "READY");
    }

    public String exportLabelsCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append("image_filename,decoded_url,label,source\n");
        datasetRepository.findAll().forEach(e ->
            sb.append(e.getImageFilename()).append(",")
              .append(e.getDecodedUrl().replace(",", "%2C")).append(",")
              .append(e.getLabel()).append(",")
              .append(e.getSource()).append("\n")
        );
        return sb.toString();
    }
}
