const $ = id => document.getElementById(id);
let points = JSON.parse(localStorage.getItem('points') || '[]');
let pos = null, prev = null, heading = null, speed = 0, watching = false, audio;
const warned = new Map();
for (let v = 30; v <= 120; v += 10) $('limit').add(new Option(`Giới hạn ${v} km/h`, v));

function say(text) {
  if (audio) {
    const o = audio.createOscillator();
    o.frequency.value = 880; o.connect(audio.destination);
    o.start(); o.stop(audio.currentTime + 0.25);
  }
  if ('speechSynthesis' in window) {
    const u = new SpeechSynthesisUtterance(text); u.lang = 'vi-VN';
    setTimeout(() => speechSynthesis.speak(u), 300);
  }
}
function unlock() {
  audio ||= new (window.AudioContext || window.webkitAudioContext)();
  audio.resume();
}
function save() { localStorage.setItem('points', JSON.stringify(points)); draw(); }
function draw() {
  $('count').textContent = points.length;
  $('list').replaceChildren(...points.map((p, i) => {
    const li = document.createElement('li'), s = document.createElement('span'), b = document.createElement('button');
    s.textContent = `${p.type}${p.limit ? ' · ' + p.limit + ' km/h' : ''} · ${p.lat.toFixed(5)}, ${p.lng.toFixed(5)}`;
    b.textContent = 'Xóa';
    b.onclick = () => { if (b.textContent === 'Xóa') b.textContent = 'Chắc chưa?'; else { points.splice(i, 1); save(); } };
    li.append(s, b); return li;
  }));
}
function show(text, cls = '') { $('alert').textContent = text; $('alert').className = cls; }

function update({ coords, timestamp }) {
  if (coords.accuracy > 60) return show(`GPS còn yếu (sai số ${Math.round(coords.accuracy)} m)`);
  const now = { lat: coords.latitude, lng: coords.longitude, t: timestamp };
  const moved = prev ? distance(prev, now) : 0;
  speed = coords.speed != null ? coords.speed * 3.6 : prev ? moved / Math.max(1, (now.t - prev.t) / 1000) * 3.6 : 0;
  if (speed > 7) {
    if (coords.heading != null && !isNaN(coords.heading)) heading = coords.heading;
    else if (moved > 8) heading = bearing(prev, now);
  }
  if (!prev || moved > 8) prev = now;
  pos = now;
  $('speed').textContent = Math.round(speed);
  const hit = nextGroup(pos, heading, points, 500);
  if (!hit) return show(points.length ? 'Không có camera đã lưu phía trước' : 'Chưa có điểm camera nào được lưu');
  const over = hit.limit && speed > hit.limit;
  const d = Math.round(hit.d / 10) * 10;
  show(`${hit.text} còn ${d} m${hit.limit ? ' · giới hạn ' + hit.limit : ''}`, over ? 'over' : 'warn');
  const seen = hit.items.map(p => warned.get(p.id) || { t: 0, over: 0 });
  const last = { t: Math.max(...seen.map(x => x.t)), over: Math.max(...seen.map(x => x.over)) };
  if (now.t - last.t > 60000) {
    say(`${hit.text} phía trước ${d} mét.${hit.limit ? ' Giới hạn ' + hit.limit : ''}`);
    last.t = now.t;
  } else if (over && now.t - last.over > 8000) {
    say('Bạn đang chạy quá tốc độ'); last.over = now.t;
  }
  hit.items.forEach(p => warned.set(p.id, { ...last }));
}
async function keepAwake() {
  try { await navigator.wakeLock?.request('screen'); } catch {}
}
document.addEventListener('visibilitychange', () => { if (watching && !document.hidden) keepAwake(); });
$('start').onclick = () => {
  unlock(); keepAwake();
  if (watching) return;
  watching = true;
  $('start').textContent = 'Đang theo dõi';
  say('Bắt đầu theo dõi'); show('Đang tìm GPS...');
  navigator.geolocation.watchPosition(update, e => show(e.code === 1 ? 'Bạn chưa cho phép dùng vị trí' : 'Mất tín hiệu GPS'),
    { enableHighAccuracy: true, maximumAge: 1000, timeout: 15000 });
};
$('add').onclick = () => {
  if (!pos) return show('Chưa có GPS. Bấm "Bắt đầu" và đợi vài giây');
  points.push({ id: Date.now(), lat: pos.lat, lng: pos.lng, heading, type: $('type').value, limit: +$('limit').value });
  warned.set(points.at(-1).id, { t: pos.t, over: 0 });
  save(); show('Đã lưu điểm camera');
};
$('test').onclick = () => { unlock(); say('Camera tốc độ phía trước 300 mét'); };
$('export').onclick = async () => {
  const text = JSON.stringify(points);
  try { await navigator.clipboard.writeText(text); show('Đã sao chép. Dán vào ghi chú để giữ'); }
  catch { $('backup').hidden = false; $('backup').value = text; $('backup').select(); }
};
$('import').onchange = async e => {
  try {
    const list = JSON.parse(await e.target.files[0].text());
    const good = list.filter(p => Number.isFinite(p.lat) && Number.isFinite(p.lng) && typeof p.type === 'string');
    const ids = new Set(points.map(p => p.id));
    points.push(...good.filter(p => !ids.has(p.id))); save(); show(`Đã nhập ${good.length} điểm`);
  } catch { show('File không đúng định dạng'); }
  e.target.value = '';
};
if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js');
draw();
