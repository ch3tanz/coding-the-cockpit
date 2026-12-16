# The emulator's test key

Fan speed and the other climate controls need `android.car.permission.CONTROL_CAR_CLIMATE`, a *signature or
privileged* permission. An app gets it when it is signed with the same key as the system. The AAOS emulator
images are signed with AOSP's **public platform test key**, so in the lab you can sign with it too (Episode 11).

It works on no real car: a car that ships is signed with the carmaker's own keys.

## Download it

Run this from the `testkey` folder:

```
B=https://android.googlesource.com/platform/build/+/refs/heads/android15-release/target/product/security
curl -s "$B/platform.pk8?format=TEXT" | base64 -d > platform.pk8
curl -s "$B/platform.x509.pem?format=TEXT" | base64 -d > platform.x509.pem
```

## Check it

```
openssl x509 -in platform.x509.pem -noout -fingerprint -sha256
```

It must print:

```
sha256 Fingerprint=C8:A2:E9:BC:CF:59:7C:2F:B6:DC:66:BE:E2:93:FC:13:F2:FC:47:EC:77:BC:6B:2B:0D:52:C1:1F:51:19:2A:B8
```

The key files are ignored by git here. They are public, but a private key in a repository sets off secret
scanners. Never sign an app you release with this key.

[CockpitLab](../CockpitLab/README.md) has the signing command.
