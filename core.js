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
// Gộp các camera cùng chiều, cách điểm gần nhất dưới 50 m; gặp trước xếp trước
function nextGroup(pos, heading, points, range) {
  const first = nextPoint(pos, heading, points, range);
  if (!first) return null;
  const items = points
    .filter(p => distance(first.p, p) <= 50 && nextPoint(pos, heading, [p], range + 50))
    .sort((a, b) => distance(pos, a) - distance(pos, b));
  const names = [...new Set(items.map(p => p.type.replace(/^Camera /, '')))];
  const last = names.pop();
  const text = 'Camera ' + (names.length ? names.join(', ') + ' và ' + last : last);
  const limits = items.map(p => p.limit).filter(Boolean);
  return { d: first.d, items, text, limit: limits.length ? Math.min(...limits) : 0 };
}
if (typeof module !== 'undefined') module.exports = { distance, bearing, angle, nextPoint, nextGroup };
