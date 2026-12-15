import type { MetadataRoute } from "next";
import { SITE_URL } from "@/lib/site";

export const dynamic = "force-static";

/** sitemap.xml: só as páginas públicas. As URLs terminam em "/" porque o site usa trailingSlash. */
export default function sitemap(): MetadataRoute.Sitemap {
  return [
    { url: `${SITE_URL}/`, changeFrequency: "weekly", priority: 1 },
    { url: `${SITE_URL}/privacidade/`, changeFrequency: "monthly", priority: 0.3 },
    { url: `${SITE_URL}/termos/`, changeFrequency: "monthly", priority: 0.3 },
  ];
}
