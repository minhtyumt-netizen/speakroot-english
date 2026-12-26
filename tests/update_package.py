"""Check a release asset against the signed channel, without access to private keys."""
import base64
import hashlib
import json
from pathlib import Path
import subprocess
import sys
import zipfile
from cryptography import x509
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric import padding


ROOT = Path(__file__).resolve().parents[1]
SIGNER = '1e881b660a356ede1982838f1e0811508717b3b7666f876c264b80cc62a7c5d1'
DOWNLOADS = 'https://github.com/minhtyumt-netizen/speakroot-english/releases/download'


def payload(raw, certificate):
    envelope = json.loads(raw)
    certificate.public_key().verify(base64.b64decode(envelope['signature']),
        envelope['payload'].encode(), padding.PKCS1v15(), hashes.SHA256())
    return json.loads(envelope['payload'])


def verify(apk):
    output = subprocess.check_output(['apksigner', 'verify', '--print-certs-pem', apk])
    cert = x509.load_pem_x509_certificate(output[output.index(b'-----BEGIN CERTIFICATE-----'):])
    assert cert.fingerprint(hashes.SHA256()).hex() == SIGNER
    release = payload((ROOT/'tea-release.json').read_bytes(), cert)
    assert release['apkBytes'] == apk.stat().st_size
    assert release['apkSha256'] == hashlib.sha256(apk.read_bytes()).hexdigest()
    version = release['apkVersion']
    code = release['apkBuild']
    assert release['apkLink'] == f'{DOWNLOADS}/v{version}/TeaEnglish-v{version}.apk'
    assert code >= release['minBuild']
    info = subprocess.check_output(['aapt2', 'dump', 'badging', apk], text=True)
    assert f"name='online.mintea.teaenglish' versionCode='{code}' versionName='{version}'" in info
    assert 'android.permission.REQUEST_INSTALL_PACKAGES' in info
    for path, digest in release['files'].items():
        assert hashlib.sha256((ROOT/path).read_bytes()).hexdigest() == digest, path
    with zipfile.ZipFile(apk) as archive:
        embedded = payload(archive.read('assets/tea-release.json'), cert)
        assert embedded['revision'] <= release['revision']
        if embedded['revision'] == release['revision']:
            assert embedded['files'] == release['files']
        for path, digest in embedded['files'].items():
            assert hashlib.sha256(archive.read('assets/web/'+path)).hexdigest() == digest, path
        assert not any(name.lower().endswith(('.p12', '.jks', '.pem', 'password.txt'))
                       for name in archive.namelist())
    print('Verified TeaEnglish', version, 'build', code, 'channel', release['revision'])


if __name__ == '__main__':
    verify(Path(sys.argv[1]))
