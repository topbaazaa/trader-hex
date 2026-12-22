/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        bg: {
          primary: '#0B0E11',
          card: '#12161C',
          elevated: '#192029',
        },
        line: '#232B36',
        gain: '#00C805',
        loss: '#FF3B30',
        accent: '#3B82F6',
        ink: {
          primary: '#F3F6FA',
          secondary: '#8F9BB0',
          muted: '#5D697C',
        },
      },
      fontFamily: {
        sans: ['Inter', 'system-ui', '-apple-system', 'sans-serif'],
      },
    },
  },
  plugins: [],
};
