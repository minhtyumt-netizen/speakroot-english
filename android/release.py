"""Sign lesson updates, optionally bundling a new Android release first."""
from pathlib import Path
from argparse import ArgumentParser
import base64, hashlib, json, os, re, subprocess, xml.etree.ElementTree as ET
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric import padding
from cryptography.hazmat.primitives.serialization import pkcs12

ROOT = Path(__file__).resolve().parent.parent
ANDROID = ROOT/'android'
CHANNEL = ROOT/'tea-release.json'
DOWNLOADS = 'https://github.com/minhtyumt-netizen/speakroot-english/releases/download'
APK_FIELDS = ('apkBuild', 'apkLink', 'apkVersion', 'apkSha256', 'apkBytes')


def encode(release, key):
    payload = json.dumps(release, ensure_ascii=False, separators=(',', ':')).encode()
    signature = key.sign(payload, padding.PKCS1v15(), hashes.SHA256())
    return json.dumps(dict(payload=payload.decode(), signature=base64.b64encode(signature).decode()),
                      ensure_ascii=False)+'\n'


def bundle(release, key, previous):
    manifest = ET.parse(ANDROID/'AndroidManifest.xml').getroot()
    ns = '{http://schemas.android.com/apk/res/android}'
    version = manifest.attrib[ns+'versionName']
    code = int(manifest.attrib[ns+'versionCode'])
    if not re.fullmatch(r'\d+\.\d+\.\d+', version) or version != release['version']:
        raise ValueError('Expected the new Android versionName')
    if code <= previous['apkBuild'] or code < release['minBuild']:
        raise ValueError('Increase versionCode')
    output = ANDROID/'build'
    output.mkdir(exist_ok=True)
    # The installed copy cannot contain a hash of itself. Only the online
    # channel carries the final APK digest and URL, signed after apksigner.
    embedded = output/'embedded.json'
    embedded.write_text(encode(dict(release, apkBuild=code, apkLink=''), key))
    subprocess.run(['bash', 'build.sh'], cwd=ANDROID, check=True,
                   env=dict(os.environ, TEA_CHANNEL=str(embedded)))
    apk = output/f'TeaEnglish-v{version}.apk'
    data = (output/'TeaEnglish.apk').read_bytes()
    if not 0 < len(data) <= 128*1024*1024:
        raise ValueError('APK size outside updater limits')
    apk.write_bytes(data)
    release.update(apkBuild=code, apkLink=f'{DOWNLOADS}/v{version}/{apk.name}',
                   apkVersion=version, apkBytes=len(data), apkSha256=hashlib.sha256(data).hexdigest())
    print('Asset', apk, release['apkSha256'])


def pack():
    args = ArgumentParser()
    args.add_argument('revision', type=int)
    args.add_argument('version')
    args.add_argument('notes')
    args.add_argument('--min-build', type=int)
    args.add_argument('--build-apk', action='store_true')
    opts = args.parse_args()
    key, cert, _ = pkcs12.load_key_and_certificates(
        Path(os.environ['TEA_KEY']).read_bytes(), Path(os.environ['TEA_PASS']).read_bytes().strip())
    wrapper = json.loads(CHANNEL.read_text())
    cert.public_key().verify(base64.b64decode(wrapper['signature']), wrapper['payload'].encode(),
                             padding.PKCS1v15(), hashes.SHA256())
    previous = json.loads(wrapper['payload'])
    if opts.revision <= previous['revision']:
        args.error('Increment the release revision')
    paths = ['index.html', 'styles.css', 'android/device.js', 'android/device.css']
    paths.extend(str(p.relative_to(ROOT)) for p in sorted(ROOT.glob('lessons/*.webp')))
    paths.extend(str(p.relative_to(ROOT)) for p in sorted(ROOT.glob('audio/*.mp3')))
    release = dict(revision=opts.revision, version=opts.version, notes=opts.notes,
                   minBuild=opts.min_build or previous['minBuild'],
                   files={path: hashlib.sha256((ROOT/path).read_bytes()).hexdigest() for path in paths})
    if opts.build_apk:
        bundle(release, key, previous)
    else:
        # Keep the last installable package discoverable even after newer lessons ship.
        release.update({k: previous[k] for k in APK_FIELDS})
        if release['minBuild'] > release['apkBuild']:
            args.error('Publish the required APK first')
    CHANNEL.write_text(encode(release, key))
    print('Channel', opts.version, opts.revision, len(paths), 'files')


if __name__ == '__main__':
    pack()
