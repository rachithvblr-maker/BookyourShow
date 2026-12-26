const b64 = bytes => btoa(String.fromCharCode(...new Uint8Array(bytes)));
const ALG = { name: "ECDSA", namedCurve: "P-256" };

async function makeKeys() {
  const k = await crypto.subtle.generateKey(ALG, true, ["sign", "verify"]);
  const abc = "abcdefghjkmnpqrstuvwxyz23456789";
  const code = [...crypto.getRandomValues(new Uint8Array(10))].map(x => abc[x % abc.length]).join("");
  return { code, pub: b64(await crypto.subtle.exportKey("spki", k.publicKey)),
           priv: await crypto.subtle.exportKey("jwk", k.privateKey) };
}

// The browser gives r||s; the Android app expects the DER form.
function toDer(sig) {
  const int = part => {
    let i = 0;
    while (i < part.length - 1 && part[i] === 0) i++;
    const v = [...part.slice(i)];
    if (v[0] & 0x80) v.unshift(0);
    return [2, v.length, ...v];
  };
  const body = [...int(sig.slice(0, 32)), ...int(sig.slice(32))];
  return new Uint8Array([0x30, body.length, ...body]);
}

async function signedCommand(jwk, cmd, minutes, ts) {
  const key = await crypto.subtle.importKey("jwk", jwk, ALG, false, ["sign"]);
  const body = `${cmd}|${minutes}|${ts}`;
  const sig = await crypto.subtle.sign({ name: "ECDSA", hash: "SHA-256" }, key, new TextEncoder().encode(body));
  return `CMD|${body}|${b64(toDer(new Uint8Array(sig)))}`;
}
