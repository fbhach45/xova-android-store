const SUPABASE_URL = "https://lgncfjgqvztwzuytwsic.supabase.co";
const SUPABASE_KEY = "sb_publishable_SWUUMCthJZ6BJRFXWEQqmA_XVYZoMH-";

module.exports = async function handler(req, res) {
  try {
    const endpoint = new URL("/rest/v1/products", SUPABASE_URL);
    endpoint.searchParams.set("select", "id,updated_at,created_at");
    endpoint.searchParams.set("is_active", "eq.true");
    endpoint.searchParams.set("stock", "gt.0");
    endpoint.searchParams.set("order", "created_at.desc");
    const response = await fetch(endpoint, { headers: { apikey: SUPABASE_KEY, Authorization: "Bearer " + SUPABASE_KEY } });
    if (!response.ok) throw new Error("Product feed unavailable");
    const products = await response.json();
    const urls = ['<url><loc>https://xova-collection.vercel.app/</loc></url>', ...products.map((p) => {
      const loc = "https://xova-collection.vercel.app/product.html?id=" + encodeURIComponent(p.id);
      const date = p.updated_at || p.created_at;
      const lastmod = date && !Number.isNaN(Date.parse(date)) ? "<lastmod>" + new Date(date).toISOString().slice(0, 10) + "</lastmod>" : "";
      return "<url><loc>" + loc + "</loc>" + lastmod + "</url>";
    })];
    res.setHeader("Content-Type", "application/xml; charset=utf-8");
    res.setHeader("Cache-Control", "public, s-maxage=300, stale-while-revalidate=600");
    res.status(200).send('<?xml version="1.0" encoding="UTF-8"?><urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">' + urls.join("") + "</urlset>");
  } catch (error) {
    res.setHeader("Content-Type", "text/plain; charset=utf-8");
    res.status(500).send("Sitemap temporarily unavailable");
  }
};