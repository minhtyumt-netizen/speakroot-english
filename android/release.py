"""Generate a signed channel from the files that run in TeaEnglish, never from personal data."""
from pathlib import Path
from argparse import ArgumentParser
import base64, hashlib, json, os
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric import padding
from cryptography.hazmat.primitives.serialization import pkcs12

ROOT = Path(__file__).resolve().parent.parent
def pack():
    args = ArgumentParser()
    args.add_argument('revision', type=int)
    args.add_argument('version')
    args.add_argument('notes')
    args.add_argument('--min-build', type=int, default=1)
    args.add_argument('--apk-build', type=int, default=1)
    args.add_argument('--apk-link', default='')
    opts = args.parse_args()
    paths = ['index.html','styles.css','android/device.js','android/device.css']
    paths.extend(str(p.relative_to(ROOT)) for p in sorted(ROOT.glob('lessons/*.webp')))
    paths.extend(str(p.relative_to(ROOT)) for p in sorted(ROOT.glob('audio/*.mp3')))
    release = dict(revision=opts.revision, version=opts.version, notes=opts.notes,
                   minBuild=opts.min_build, apkBuild=opts.apk_build, apkLink=opts.apk_link,
                   files={path: hashlib.sha256((ROOT/path).read_bytes()).hexdigest() for path in paths})
    payload = json.dumps(release, ensure_ascii=False, separators=(',',':')).encode()
    key, _, _ = pkcs12.load_key_and_certificates(
        Path(os.environ['TEA_KEY']).read_bytes(), Path(os.environ['TEA_PASS']).read_bytes().strip())
    signature = key.sign(payload, padding.PKCS1v15(), hashes.SHA256())
    document = dict(payload=payload.decode(), signature=base64.b64encode(signature).decode())
    (ROOT/'tea-release.json').write_text(json.dumps(document,ensure_ascii=False)+'\n')
    print('Channel', opts.version, opts.revision, len(paths), 'files')

if __name__=='__main__':
    pack()
