// Chỉ dùng trong APK: định vị và giọng đọc do phần Android đảm nhiệm
let muted = false;
const webSave = save;
save = function () { webSave(); Android.setPoints(localStorage.getItem('points') || '[]'); };
say = text => { if (!muted) Android.say(text); };
Object.defineProperty(navigator, 'geolocation', { value: { watchPosition(ok, err) {
  window._loc = o => { muted = true; ok(o); muted = false; };
  window._denied = err;
} } });
$('start').addEventListener('click', () => Android.start());
Android.setPoints(localStorage.getItem('points') || '[]');
