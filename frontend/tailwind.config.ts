import type { Config } from 'tailwindcss';

export default {
  darkMode: 'class',
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        navy: {
          950: '#070B14',
          900: '#0B1120',
          850: '#111827',
          800: '#162033',
          700: '#1E293B',
        },
      },
    },
  },
  plugins: [],
} satisfies Config;
