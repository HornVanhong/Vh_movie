import type { Config } from "tailwindcss";

const config: Config = {
  darkMode: ["class"],
  content: [
    "./src/pages/**/*.{js,ts,jsx,tsx,mdx}",
    "./src/components/**/*.{js,ts,jsx,tsx,mdx}",
    "./src/app/**/*.{js,ts,jsx,tsx,mdx}",
  ],
  theme: {
    extend: {
      colors: {
        cinema: {
          bg: "#09090B",
          surface: "#111114",
          card: "#18181B",
          accent: "#E50914",
          accentHover: "#B91C1C",
        },
      },
    },
  },
  plugins: [],
};

export default config;
