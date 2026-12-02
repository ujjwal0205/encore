import type { NextConfig } from "next";

const BACKEND_URL = process.env.BACKEND_URL ?? "http://localhost:8081";

const nextConfig: NextConfig = {
  turbopack: {
    rules: {
      "*.css": {
        loaders: ["@tailwindcss/turbopack"],
        as: "*.css",
      },
    },
  },

  //Browser sirf:3001 se baat karo, backend:8081 se nahi. Ye proxy kar dega.
  async rewrites() {
    return [
      {
        //Health ek special case hai,
        source: "/api/health",
        destination: `${BACKEND_URL}/actuator/health`,
      },
      {
        // Baaki saari API: /api/events -> :8081/api/events
        // ':path*' = '/api/' ke baad kuch bhi ho
        source: "/api/:path*",
        destination: `${BACKEND_URL}/api/:path*`,
      },
    ];
  },
};

export default nextConfig;
