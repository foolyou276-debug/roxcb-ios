# ROXCB iOS — Native Java Liquid Glass Launcher

## Termux se GitHub par Push & APK Download
```bash
unzip ROXCB-iOS.zip
cd ROXCB-iOS
git init -b main
git add .
git commit -m "ROXCB iOS v1.0"
gh repo create roxcb-ios --public --source=. --remote=origin --push
sleep 5
gh run watch
gh run download -n ROXCB-iOS-debug -D /sdcard/Download/ROXCB_iOS
```
