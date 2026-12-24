// XOVA -> Steadfast server-side parcel booking.
// Credentials are read only from Vercel environment variables.
const SUPABASE_URL = "https://lgncfjgqvztwzuytwsic.supabase.co";
const SUPABASE_ANON_KEY = "sb_publishable_SWUUMCthJZ6BJRFXWEQqmA_XVYZoMH-";
const STEADFAST_URL = "https://portal.packzy.com/api/v1";

function send(res, code, body) {
  res.statusCode = code;
  res.setHeader("Content-Type", "application/json; charset=utf-8");
  res.setHeader("Cache-Control", "no-store");
  res.end(JSON.stringify(body));
}
async function supabase(path, token, options = {}) {
  const response = await fetch(SUPABASE_URL + path, {
    ...options,
    headers: {
      apikey: SUPABASE_ANON_KEY,
      Authorization: "Bearer " + token,
      "Content-Type": "application/json",
      ...(options.headers || {})
    }
  });
  const text = await response.text();
  let data = null;
  try { data = text ? JSON.parse(text) : null; } catch {}
  if (!response.ok) throw new Error(data?.message || data?.msg || "Supabase request failed (" + response.status + ")");
  return data;
}
function normalizePhone(value) {
  let digits = String(value || "").replace(/\D/g, "");
  if (digits.startsWith("8801") && digits.length === 13) digits = "0" + digits.slice(3);
  if (digits.startsWith("008801") && digits.length === 15) digits = "0" + digits.slice(5);
  if (!/^01[3-9]\d{8}$/.test(digits)) throw new Error("Customer phone must be a valid 11-digit Bangladesh mobile number.");
  return digits;
}
module.exports = async (req, res) => {
  if (req.method !== "POST") return send(res, 405, { error: "POST method required." });
  const apiKey = process.env.STEADFAST_API_KEY;
  const secretKey = process.env.STEADFAST_SECRET_KEY;
  if (!apiKey || !secretKey) return send(res, 503, { error: "Steadfast API credentials are missing from Vercel Environment Variables." });
  const auth = req.headers.authorization || "";
  const token = auth.startsWith("Bearer ") ? auth.slice(7) : "";
  if (!token) return send(res, 401, { error: "Admin login required." });

  try {
    const user = await supabase("/auth/v1/user", token);
    if (!user?.id) return send(res, 401, { error: "Admin session is invalid. Please login again." });
    const profiles = await supabase("/rest/v1/profiles?id=eq." + encodeURIComponent(user.id) + "&role=eq.admin&select=id&limit=1", token);
    if (!profiles?.length) return send(res, 403, { error: "Only XOVA Admin can book parcels." });

    let barcode = String(req.body?.barcode || "").trim();
    if (barcode.startsWith("XOVA-")) barcode = barcode.slice(5);
    if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(barcode)) {
      return send(res, 400, { error: "Invalid XOVA barcode. Scan the barcode printed on the order invoice." });
    }
    const orderRows = await supabase(
      "/rest/v1/orders?id=eq." + encodeURIComponent(barcode) +
      "&select=id,customer_name,phone,address,total,status,steadfast_status,steadfast_consignment_id,steadfast_tracking_code,steadfast_booked_at&limit=1",
      token
    );
    const order = orderRows?.[0];
    if (!order) return send(res, 404, { error: "Order not found or this account cannot access it." });
    if (order.steadfast_consignment_id && order.steadfast_tracking_code) {
      return send(res, 200, { alreadyBooked: true, consignment: {
        consignment_id: order.steadfast_consignment_id,
        tracking_code: order.steadfast_tracking_code,
        status: order.steadfast_status || "booked"
      }});
    }
    if (["Cancelled", "Returned"].includes(order.status)) return send(res, 409, { error: "Cancelled/Returned orders cannot be booked." });
    if (!order.customer_name || !order.address || Number(order.total) < 0) return send(res, 422, { error: "Order is missing required recipient or COD details." });

    // Atomic claim: only one scan can move an unbooked/failed order into booking.
    let claim = await supabase(
      "/rest/v1/orders?id=eq." + encodeURIComponent(order.id) + "&steadfast_status=is.null",
      token,
      { method: "PATCH", headers: { Prefer: "return=representation" }, body: JSON.stringify({ steadfast_status: "booking", steadfast_error: null }) }
    );
    if (!claim?.length && order.steadfast_status === "failed") {
      claim = await supabase(
        "/rest/v1/orders?id=eq." + encodeURIComponent(order.id) + "&steadfast_status=eq.failed",
        token,
        { method: "PATCH", headers: { Prefer: "return=representation" }, body: JSON.stringify({ steadfast_status: "booking", steadfast_error: null }) }
      );
    }
    if (!claim?.length) {
      const latest = await supabase("/rest/v1/orders?id=eq." + encodeURIComponent(order.id) + "&select=steadfast_status,steadfast_consignment_id,steadfast_tracking_code&limit=1", token);
      const state = latest?.[0];
      if (state?.steadfast_consignment_id) return send(res, 200, { alreadyBooked: true, consignment: { consignment_id: state.steadfast_consignment_id, tracking_code: state.steadfast_tracking_code, status: state.steadfast_status } });
      return send(res, 409, { error: state?.steadfast_status === "booking" ? "This order is already being booked. Please wait." : "This order cannot be claimed for booking." });
    }

    const invoice = "XOVA-" + order.id;
    const payload = {
      invoice,
      recipient_name: String(order.customer_name).trim().slice(0, 100),
      recipient_phone: normalizePhone(order.phone),
      recipient_address: String(order.address).trim().slice(0, 250),
      cod_amount: Math.round(Number(order.total)),
      note: "XOVA Collection order " + order.id
    };

    let courierData;
    try {
      const response = await fetch(STEADFAST_URL + "/create_order", {
        method: "POST",
        headers: { "Api-Key": apiKey, "Secret-Key": secretKey, "Content-Type": "application/json", Accept: "application/json" },
        body: JSON.stringify(payload)
      });
      courierData = await response.json().catch(() => ({}));
      if (!response.ok || !courierData?.consignment?.consignment_id || !courierData?.consignment?.tracking_code) {
        const message = courierData?.message || courierData?.error || "Steadfast rejected this parcel (HTTP " + response.status + ").";
        await supabase("/rest/v1/orders?id=eq." + encodeURIComponent(order.id), token, {
          method: "PATCH", body: JSON.stringify({ steadfast_status: "failed", steadfast_error: String(message).slice(0, 500) })
        });
        return send(res, 502, { error: message });
      }
    } catch (error) {
      // Do not automatically retry an ambiguous network timeout: the courier may already have created it.
      await supabase("/rest/v1/orders?id=eq." + encodeURIComponent(order.id), token, {
        method: "PATCH", body: JSON.stringify({ steadfast_status: "unknown", steadfast_error: "Courier response was not confirmed. Check Steadfast by invoice before retrying." })
      }).catch(() => {});
      return send(res, 502, { error: "Steadfast response could not be confirmed. Check the merchant panel before scanning again." });
    }

    const consignment = courierData.consignment;
    await supabase("/rest/v1/orders?id=eq." + encodeURIComponent(order.id), token, {
      method: "PATCH",
      body: JSON.stringify({
        steadfast_status: consignment.status || "booked",
        steadfast_consignment_id: consignment.consignment_id,
        steadfast_tracking_code: consignment.tracking_code,
        steadfast_booked_at: new Date().toISOString(),
        steadfast_error: null
      })
    });
    return send(res, 200, { alreadyBooked: false, consignment: {
      consignment_id: consignment.consignment_id,
      tracking_code: consignment.tracking_code,
      status: consignment.status || "booked"
    }});
  } catch (error) {
    return send(res, 500, { error: error.message || "Parcel booking failed." });
  }
};
