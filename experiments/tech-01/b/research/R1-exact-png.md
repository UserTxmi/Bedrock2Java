# B-R1.3 · Exact PNG byte cap, independent reproduction

Run in `experiments/tech-01/b/` after building the pinned converter. Set `JAVA_HOME` to its verified JDK, and `PYTHONPATH=tests`. This optional reviewer probe used the already available Pillow 13.0.0 to check the generated images independently; it is **not** required to build or run the converter. Nothing is installed globally. Both vectors are synthesized in temporary directories. No binary is shipped.

The original worker's 1-MiB invalid-signature test established cap precedence, **not** successful handling of a valid image at the exact limit. For the reviewer's positive/negative pair only the storage representation changes, not the 256×256 RGBA16 pixels. Nonempty, byte-aligned DEFLATE stored blocks and 1–5 IDAT chunks make the precise file lengths reproducible. Zlib output, chunk CRCs, and a decoded sample are checked independently of the converter.

```sh
PYTHONDONTWRITEBYTECODE=1 PYTHONPATH=tests python3 - <<'PY'
import hashlib, io, os, struct, tempfile, zlib
from pathlib import Path
from types import SimpleNamespace
from PIL import Image
from blackbox import fresh, invoke, read_payload, refusal, snapshot
from isolate import preflight
from r1_profile import png_chunk

def make_png(size):
    scan = (b'\0' + bytes.fromhex('ffff 1212 0000 ffff') * 256) * 256
    parts = next(k for k in range(1, 6) if (size - len(scan) - 63 - 12*(k-1)) % 5 == 0)
    count = (size - len(scan) - 63 - 12*(parts-1)) // 5
    base, extra = divmod(len(scan), count)
    buf = bytearray(b'\x78\x01')
    cursor = 0
    for idx in range(count):
        n = base + (idx < extra)
        assert 0 < n < 65536
        buf += struct.pack('<BHH', int(idx == count-1), n, 65535-n)
        buf += scan[cursor:cursor+n]
        cursor += n
    buf += struct.pack('>I', zlib.adler32(scan))
    assert zlib.decompress(buf) == scan
    header = struct.pack('>IIBBBBB', 256, 256, 16, 6, 0, 0, 0)
    data = b'\x89PNG\r\n\x1a\n' + png_chunk(b'IHDR', header) + b''.join(
        png_chunk(b'IDAT', buf[len(buf)*i//parts:len(buf)*(i+1)//parts]) for i in range(parts)
    ) + png_chunk(b'IEND', b'')
    assert len(data) == size
    with Image.open(io.BytesIO(data)) as im:
        im.load()
        assert im.mode == 'RGBA' and im.size == (256, 256) and im.getpixel((0, 0)) == (255, 18, 0, 255)
    return data

with tempfile.TemporaryDirectory(prefix='r1-review-') as work:
    ctx = SimpleNamespace(cases=Path('../../../docs/research/TECH-01/shared/cases').resolve(),
                          jar=Path('build/libs/converter.jar').resolve(),
                          jdk=Path(os.environ['JAVA_HOME']).resolve(), work=Path(work))
    source, previous = fresh(ctx, 'ruby')
    oracles = [p for p in ctx.cases.glob('*/expected/**/*') if p.is_file()]
    assert len(oracles) == 5
    print(preflight(ctx.jar, ctx.jdk, source, previous, oracles))
    asset = source / 'RP/textures/items/ruby.png'
    data = make_png(1048576)
    asset.write_bytes(data)
    rc, out = invoke(ctx, source, previous)
    assert rc.returncode == 0 and rc.stdout == rc.stderr == b''
    item, image = read_payload(out)
    assert image == data and item['sha256'] == hashlib.sha256(data).hexdigest()
    before = snapshot(previous)
    assert len(before) == 2
    print('PASS 1048576 bytes preserved', item['sha256'])
    data = make_png(1048577)
    asset.write_bytes(data)
    empty = Path(tempfile.mkdtemp(dir=work))
    for dest in (empty, previous):
        rc, _ = invoke(ctx, source, dest)
        refusal(rc, 'LIMIT-001', 3)
        assert snapshot(dest) == (before if dest == previous else {})
        assert sorted(p.name for p in dest.iterdir()) == (['payload'] if dest == previous else [])
        print('PASS 1048577 refused; inventory unchanged', hashlib.sha256(data).hexdigest())
PY
```

On 2026-12-18 the independent reviewer ran these vectors at 23:18:29–23:18:31 UTC against the assembled code tree and JAR identified in [R1](R1.md). Accepted icon SHA-256: `b58295234b47870db836aadbceb140bd71717f70f774582a3b0a2364ae8cf1d5`; rejected source: `f628fd57f6a60a62431e8331e8193f66317c38f517ff80fa3de7d416ab8a7670`. Both are valid static PNGs. This does not imply general PNG conformance or change B's stricter supported subset.
