/** @type {import('tailwindcss').Config} */
export default {
  content: ["./index.html", "./src/**/*.{ts,tsx}"],
  theme: {
    extend: {
      fontFamily: {
        display: ["'SUIT Variable'", "sans-serif"],
        body: ["'Pretendard Variable'", "sans-serif"],
      },
      boxShadow: {
        glass: "0 24px 64px rgba(0, 0, 0, 0.32)",
      },
      colors: {
        obsidian: "#06070A",
        panel: "rgba(20, 24, 31, 0.68)",
        line: "rgba(255, 255, 255, 0.08)",
        ambersoft: "#D7A85E",
        goldglow: "#F0D5A4",
        mintsoft: "#86D6C3",
      },
      backgroundImage: {
        "ivi-grid":
          "radial-gradient(circle at top, rgba(215,168,94,0.12), transparent 38%), linear-gradient(180deg, rgba(255,255,255,0.04), rgba(255,255,255,0))",
      },
    },
  },
  plugins: [],
};
