// Tính toán thuần, không đụng giao diện
const R = 6371000, rad = d => d * Math.PI / 180;
function distance(a, b) {
  const x = Math.sin(rad(b.lat - a.lat) / 2) ** 2 +
    Math.cos(rad(a.lat)) * Math.cos(rad(b.lat)) * Math.sin(rad(b.lng - a.lng) / 2) ** 2;
  return 2 * R * Math.asin(Math.sqrt(x));
}
function bearing(a, b) {
  const y = Math.sin(rad(b.lng - a.lng)) * Math.cos(rad(b.lat));
  const x = Math.cos(rad(a.lat)) * Math.sin(rad(b.lat)) -
    Math.sin(rad(a.lat)) * Math.cos(rad(b.lat)) * Math.cos(rad(b.lng - a.lng));
  return (Math.atan2(y, x) * 180 / Math.PI + 360) % 360;
}
const angle = (a, b) => Math.abs(((a - b + 540) % 360) - 180);
// Điểm gần nhất đang ở phía trước và đúng chiều chạy
function nextPoint(pos, heading, points, range) {
  let best = null;
  for (const p of points) {
    const d = distance(pos, p);
    if (d > range) continue;
    if (heading != null) {
      if (d > 30 && angle(heading, bearing(pos, p)) > 45) continue;
      if (p.heading != null && angle(heading, p.heading) > 60) continue;
    }
    if (!best || d < best.d) best = { p, d };
  }
  return best;
}
if (typeof module !== 'undefined') module.exports = { distance, bearing, angle, nextPoint };
