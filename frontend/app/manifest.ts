import type { MetadataRoute } from "next";

export default function manifest(): MetadataRoute.Manifest {
  return {
    name: "Leme",
    short_name: "Leme",
    description: "Você no comando do seu dinheiro",
    start_url: "/",
    display: "standalone",
    background_color: "#f6f7f9",
    theme_color: "#0c5a8a",
    lang: "pt-BR",
    icons: [
      { src: "/icon-192.png", sizes: "192x192", type: "image/png" },
      { src: "/icon-512.png", sizes: "512x512", type: "image/png" },
      { src: "/icon-512.png", sizes: "512x512", type: "image/png", purpose: "maskable" },
    ],
  };
}
