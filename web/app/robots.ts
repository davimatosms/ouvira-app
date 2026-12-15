import type { MetadataRoute } from "next";
import { SITE_URL } from "@/lib/site";

export const dynamic = "force-static";

/** robots.txt: a landing e as páginas legais entram no Google; o app, o login e os links compartilhados não. */
export default function robots(): MetadataRoute.Robots {
  return {
    rules: [{ userAgent: "*", allow: "/", disallow: ["/app/", "/entrar/", "/c/", "/extensao/", "/lista-de-espera/"] }],
    sitemap: `${SITE_URL}/sitemap.xml`,
  };
}
