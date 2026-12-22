"""Check native dependencies, JNI exports and both Android packaging steps."""
from pathlib import Path
import re
import subprocess
import sys
import zipfile

folder, llvm, triple = map(Path, sys.argv[1:4])
files = {p.name for p in folder.glob("*.so")}
def require(ok, message):
    if not ok:
        raise SystemExit(message)

required = {"libfreerdp-android.so", "libfreerdp3.so", "libfreerdp-client3.so", "libwinpr3.so"}
require(required <= files, f"Missing libraries {required - files}")
system = llvm / "sysroot/usr/lib" / triple / "24"
for name in sorted(files):
    output = subprocess.check_output([llvm / "bin/llvm-readelf", "-d", folder / name], text=True)
    for dep in re.findall(r"NEEDED.*?\[(.*?)\]", output):
        require(dep in files or (system / dep).exists(), f"{name} needs missing {dep}")
symbols = subprocess.check_output([llvm / "bin/llvm-nm", "-D", "--defined-only",
                                  folder / "libfreerdp-android.so"], text=True)
java = Path("core-remote/src/main/java/com/freerdp/freerdpcore/services/LibFreeRDP.java").read_text()
for fn in re.findall(r"native \w+ (freerdp_\w+)\(", java):
    symbol = 'Java_com_freerdp_freerdpcore_services_LibFreeRDP_' + fn.replace('_', '_1')
    require(symbol in symbols, f"Missing JNI export {symbol}")
for archive in sys.argv[4:]:
    prefix = "jni" if archive.endswith(".aar") else "lib"
    with zipfile.ZipFile(archive) as z:
        for name in files:
            path = f"{prefix}/{folder.name}/{name}"
            require(path in z.namelist() and z.getinfo(path).file_size > 0, f"{archive} lacks {path}")
    print("Verified", archive)
print("Checked", len(files), "native libraries for", folder.name)
