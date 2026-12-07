/** @type {import('tailwindcss').Config} */
export default {
  content: [
    "./index.html",
    "./src/**/*.{js,ts,jsx,tsx}",
  ],
  theme: {
    extend: {
      colors: {
        primary:    '#08080F',
        surface:    '#0F0F1A',
        card:       '#111120',
        'card-2':   '#16162A',
        border:     'rgba(255,255,255,0.06)',
        danger:     '#FF4D6A',
        warning:    '#F59E0B',
        safe:       '#22D47A',
      },
      fontFamily: {
        sans: ['Plus Jakarta Sans', 'system-ui', 'sans-serif'],
      },
    },
  },
  plugins: [],
}
