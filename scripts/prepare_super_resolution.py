"""Fetch the exact private-development Real-ESRGAN ONNX model at build time, not at app runtime."""
import hashlib
import os
import pathlib
import shutil
import tempfile
import urllib.request

URL = "https://huggingface.co/SteveShines-0123/realesr-general-x4v3-onnx/resolve/main/realesr-general-x4v3.onnx"
SHA = "7bc44e7f543da864a669e1840e30d82f8ae39ed213507b458415ec472e479aeb"
SIZE = 4_859_159

def valid(path):
    return path.is_file() and path.stat().st_size == SIZE and hashlib.sha256(path.read_bytes()).hexdigest() == SHA

def prepare():
    cache = pathlib.Path(os.environ.get("GRADLE_USER_HOME", str(pathlib.Path.home()/".gradle"))) / "lumen-models"
    cache.mkdir(parents=True, exist_ok=True)
    model = cache / (SHA + ".onnx")
    if not valid(model):
        with tempfile.NamedTemporaryFile(dir=cache, delete=False) as temp:
            p = pathlib.Path(temp.name)
            try:
                with urllib.request.urlopen(URL, timeout=60) as src:
                    n=0
                    while chunk := src.read(65536):
                        n+=len(chunk)
                        if n>SIZE: raise ValueError("Unexpected model size")
                        temp.write(chunk)
                temp.flush()
                if not valid(p): raise ValueError("Real-ESRGAN SHA256 mismatch; refusing to build")
                os.replace(p, model)
            finally:
                p.unlink(missing_ok=True)
    target=pathlib.Path("android/app/src/main/assets/models/realesr-general-x4v3.onnx")
    target.parent.mkdir(parents=True,exist_ok=True)
    shutil.copyfile(model,target)
    if not valid(target): raise ValueError("Copied model failed verification")
    print("Real-ESRGAN model SHA-256 verified: "+SHA)

if __name__ == "__main__":
    prepare()
