#!/usr/bin/env python3
"""Print the SHA-256 fingerprint of the signing certificate(s) in an APK (APK Signature Scheme v2/v3, and v1 if any).
No Android SDK needed. Usage: tools/apk_cert.py <apk> [<apk> ...]
Used before every release: the fingerprint must equal SIGNING_FINGERPRINT.txt, otherwise the APK cannot update the
copy installed on the owner's devices (Android refuses updates signed with a different key)."""
import hashlib, struct, sys, zipfile

def u32(b, o): return struct.unpack_from('<I', b, o)[0]
def u64(b, o): return struct.unpack_from('<Q', b, o)[0]

def lp(b, o):                       # length-prefixed slice
    n = u32(b, o); return b[o + 4:o + 4 + n], o + 4 + n

def signing_block(data):
    eocd = data.rfind(b'PK\x05\x06')
    cd_off = u32(data, eocd + 16)
    if data[cd_off - 16:cd_off] != b'APK Sig Block 42': return None
    size = u64(data, cd_off - 24)
    start = cd_off - size - 8
    return data[start + 8:cd_off - 24]

def certs(path):
    data = open(path, 'rb').read()
    out = {}
    blk = signing_block(data)
    if blk:
        o = 0
        while o < len(blk):
            ln = u64(blk, o); bid = u32(blk, o + 8); val = blk[o + 12:o + 8 + ln]; o += 8 + ln
            scheme = {0x7109871a: 'v2', 0xf05368c0: 'v3', 0x1b93ad61: 'v3.1'}.get(bid)
            if not scheme: continue
            signers, _ = lp(val, 0); so = 0
            while so < len(signers):
                signer, so = lp(signers, so)
                signed, _ = lp(signer, 0)
                _, p = lp(signed, 0)            # digests
                cl, _ = lp(signed, p)           # certificates
                co = 0
                while co < len(cl):
                    der, co = lp(cl, co)
                    out.setdefault(hashlib.sha256(der).hexdigest(), set()).add(scheme)
    with zipfile.ZipFile(path) as z:
        for n in z.namelist():
            if n.startswith('META-INF/') and n.upper().endswith(('.RSA', '.DSA', '.EC')):
                out.setdefault('v1:' + n, set()).add('v1 (see keytool -printcert -jarfile)')
    return out

if __name__ == '__main__':
    bad = 0
    for p in sys.argv[1:]:
        c = certs(p)
        if not c: print(f'{p}: NO SIGNATURE FOUND'); bad = 1
        for fp, s in c.items(): print(f'{fp}  {"+".join(sorted(s))}  {p}')
    sys.exit(bad)
