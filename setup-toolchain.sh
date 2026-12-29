#!/usr/bin/env bash
# Linux x86_64, curl, unzip, Java runtime, Python 3.
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p toolchain
cd toolchain
curl -fL --retry 2 https://dl.google.com/android/repository/repository2-3.xml -o repository.xml
curl -fL --retry 2 https://dl.google.com/android/repository/platform-35_r02.zip -o platform.zip
curl -fL --retry 2 https://dl.google.com/android/repository/build-tools_r35_linux.zip -o build-tools.zip
python3 - <<'PY'
import hashlib,xml.etree.ElementTree as E
root=E.parse("repository.xml").getroot()
wanted={"platform-35_r02.zip":"platform.zip","build-tools_r35_linux.zip":"build-tools.zip"}
verified=set()
for complete in root.iter("complete"):
    url=complete.findtext("url")
    if url in wanted:
        node=complete.find("checksum")
        kind=node.get("type","sha1").replace("-","")
        h=hashlib.new(kind)
        with open(wanted[url],"rb") as f:
            for b in iter(lambda:f.read(1024*1024),b""):h.update(b)
        if h.hexdigest()!=node.text.strip():raise SystemExit("Checksum mismatch: "+url)
        verified.add(url)
if verified!=set(wanted):raise SystemExit("Missing official SDK checksum")
print("Android SDK checksums verified.")
PY
unzip -oq platform.zip
unzip -oq build-tools.zip
curl -fL --retry 2 https://repo.maven.apache.org/maven2/org/eclipse/jdt/ecj/3.39.0/ecj-3.39.0.jar -o ecj.jar
curl -fL --retry 2 https://repo.maven.apache.org/maven2/org/eclipse/jdt/ecj/3.39.0/ecj-3.39.0.jar.sha1 -o ecj.sha1
echo "$(cat ecj.sha1)  ecj.jar" | sha1sum -c
