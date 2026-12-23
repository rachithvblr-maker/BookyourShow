// Book Your Show online server (Google Apps Script).
// 1. Change the password below. Only BYS Studio needs it.
var ADMIN_PASSWORD = 'change-me';

var DEFAULT_SHOW = { movie: 'Movie Night', when: 'Tonight 8 PM', upi: '', pin: '1234' };
var DEFAULT_LAYOUT = { screen: 'top', seats: '1:2:2:100;2:3:2:100;3:4:2:100;4:5:2:100' };

function doPost(e) {
  var lock = LockService.getScriptLock();
  lock.waitLock(20000);
  var out;
  try { out = handle(e.parameter); }
  catch (err) { out = fail('Something went wrong'); }
  finally { lock.releaseLock(); }
  return ContentService.createTextOutput(JSON.stringify(out)).setMimeType(ContentService.MimeType.JSON);
}

function fail(m) { return { ok: false, error: m }; }
function props() { return PropertiesService.getScriptProperties(); }
function read(k, d) { var v = props().getProperty(k); return v ? JSON.parse(v) : d; }
function write(k, v) { props().setProperty(k, JSON.stringify(v)); }
function bookings() {
  var all = props().getProperties();
  return Object.keys(all).filter(function (k) { return k.indexOf('b_') === 0; }).sort()
    .map(function (k) { return JSON.parse(all[k]); });
}
function seatMap(layout) {
  var m = {};
  layout.split(';').forEach(function (s) {
    if (/^\d{1,4}:[0-7]:\d:\d{1,6}$/.test(s)) { var p = s.split(':'); m[p[0]] = +p[3]; }
  });
  return m;
}
function taken() {
  var t = {};
  bookings().forEach(function (b) { b.seats.split(',').forEach(function (s) { t[s] = 1; }); });
  return t;
}

function handle(a) {
  var show = read('show', DEFAULT_SHOW);
  var admin = false;
  var cache = CacheService.getScriptCache(), fails = +(cache.get('fails') || 0);
  if (a.password !== undefined) {
    if (ADMIN_PASSWORD === 'change-me') return fail('Change ADMIN_PASSWORD in the script and deploy again');
    if (fails >= 30) return fail('Too many wrong tries. Wait 10 minutes.');
    if (a.password !== ADMIN_PASSWORD) { cache.put('fails', String(fails + 1), 600); return fail('Wrong password'); }
    admin = true;
  } else {
    if (fails >= 30) return fail('Too many wrong tries. Wait 10 minutes.');
    if (a.pin !== show.pin) { cache.put('fails', String(fails + 1), 600); return fail('Wrong PIN'); }
  }

  if (a.action === 'state') return state(admin);
  if (a.action === 'book') return book(a, show);
  if (a.action === 'utr') return update(a.id, 'utr', String(a.utr || '').slice(0, 40));
  if (!admin) return fail('Not allowed');
  if (a.action === 'show') {
    write('show', { movie: String(a.movie).slice(0, 100), when: String(a.when).slice(0, 100), upi: String(a.upi).slice(0, 100), pin: String(a.pin).slice(0, 20) });
    return state(true);
  }
  if (a.action === 'layout') {
    var m = seatMap(a.seats || '');
    if (Object.keys(taken()).some(function (s) { return !(s in m); })) return fail("A booked seat can't be removed. Cancel its booking first.");
    write('layout', { screen: a.screen, seats: a.seats || '' });
    return state(true);
  }
  if (a.action === 'paid') return update(a.id, 'status', 'PAID');
  if (a.action === 'release') { props().deleteProperty('b_' + a.id); return state(true); }
  if (a.action === 'newshow') { bookings().forEach(function (b) { props().deleteProperty('b_' + b.id); }); return state(true); }
  return fail('Not allowed');
}

function state(admin) {
  var show = read('show', DEFAULT_SHOW), layout = read('layout', DEFAULT_LAYOUT);
  var out = { ok: true, movie: show.movie, when: show.when, upi: show.upi, screen: layout.screen, seats: layout.seats, bookings: bookings() };
  if (admin) out.pin = show.pin;
  return out;
}

function book(a, show) {
  var name = String(a.name || '').trim().slice(0, 40), chosen = String(a.seats || '');
  if (!name || !chosen) return fail('Enter your name and pick a seat');
  var prices = seatMap(read('layout', DEFAULT_LAYOUT).seats), used = taken(), total = 0;
  var ok = chosen.split(',').every(function (s) {
    if (!prices.hasOwnProperty(s) || used[s]) return false;
    used[s] = 1; total += prices[s]; return true;
  });
  if (!ok) return fail('That seat is not available');
  var id = String(Date.now());
  write('b_' + id, { id: id, name: name, seats: chosen, amount: String(total), status: 'PENDING', utr: '' });
  return { ok: true, id: id, amount: total, upi: show.upi };
}

function update(id, field, value) {
  var b = read('b_' + id, null);
  if (!b) return fail('Booking not found');
  b[field] = value;
  write('b_' + id, b);
  return { ok: true };
}
