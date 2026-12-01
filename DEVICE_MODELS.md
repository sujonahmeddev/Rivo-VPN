# 📋 Device Model List — মডেল ধরে কোন APK?

নিজের ফোনের মডেল খুঁজুন (GitHub পেজে **Ctrl+F** দিয়ে সার্চ করুন):

- মডেল **arm64** তালিকায় থাকলে → `NEW-PHONES-arm64` ফাইল
- মডেল **arm32** তালিকায় থাকলে → `OLD-PHONES-arm32` ফাইল
- **না পেলে / doubt হলে → `ALL-PHONES-universal`** (সব ফোনে চলে)
- install-এ "App not installed" বললে অন্যটা বা universal নিন — কোনো ক্ষতি হবে না।
- কিছু মডেলের region-variant-এ ফল ভিন্ন হতে পারে; universal সবসময় নিরাপদ।

---

## Samsung

### arm64 (NEW-PHONES)
Galaxy S6, S6 Edge, S6 Edge+, S7, S7 Edge, S8, S8+, S9, S9+, S10e, S10, S10+, S10 5G, S10 Lite, S20, S20+, S20 Ultra, S20 FE, S21, S21+, S21 Ultra, S21 FE, S22, S22+, S22 Ultra, S23, S23+, S23 Ultra, S23 FE, S24, S24+, S24 Ultra, S24 FE, S25, S25+, S25 Ultra
Galaxy Note 5, Note 7, Note 8, Note 9, Note 10, Note 10+, Note 10 Lite, Note 20, Note 20 Ultra
Galaxy Z Fold, Z Fold 2, Z Fold 3, Z Fold 4, Z Fold 5, Z Fold 6, Z Flip, Z Flip 3, Z Flip 4, Z Flip 5, Z Flip 6
Galaxy A14, A14 5G, A15, A16, A24, A25, A30, A30s, A31, A32, A32 5G, A33 5G, A34, A35, A40, A42 5G, A50, A50s, A51, A51 5G, A52, A52 5G, A52s, A53, A54, A55, A60, A70, A70s, A71, A71 5G, A72, A73, A80, A90 5G
Galaxy M14, M15, M30, M30s, M31, M31s, M32, M33, M34, M40, M51, M52, M53, M54, M55, M62
Galaxy F41, F42 5G, F52 5G, F54, F55, F62
Galaxy XCover 5, XCover 6 Pro, XCover 7

### arm32 (OLD-PHONES)
Galaxy J1, J1 Ace, J1 Mini, J2, J2 Core, J2 Prime, J2 Pro, J3, J3 Prime, J3 Pro, J4, J4 Core, J4+, J5, J5 Prime, J5 Pro, J6, J6+, J7, J7 Core, J7 Duo, J7 Max, J7 Neo, J7 Nxt, J7 Prime, J7 Prime 2, J7 Pro, J8
Galaxy A3 (2016), A3 (2017), A5 (2016), A5 (2017), A7 (2016), A7 (2017), A10, A10e, A10s, A20, A20e, A2 Core
Galaxy Grand Prime, Grand Prime+, Grand 2, On5, On5 Pro, On7, On7 Prime, On8, Core Prime, Core 2, Ace 4
Galaxy S5, S5 Mini, S5 Neo, S4, Note 4, Note 3, Alpha

## Xiaomi / Redmi / Poco

### arm64 (NEW-PHONES)
Redmi Note 8, Note 8T, Note 8 Pro, Note 9, Note 9S, Note 9 Pro, Note 9 Pro Max, Note 10, Note 10S, Note 10 5G, Note 10 Pro, Note 10 Pro Max, Note 11, Note 11S, Note 11 5G, Note 11 Pro, Note 11 Pro 5G, Note 11 Pro+, Note 12, Note 12 5G, Note 12S, Note 12 Pro, Note 12 Pro 5G, Note 12 Pro+, Note 12 Turbo, Note 13, Note 13 5G, Note 13 Pro, Note 13 Pro 5G, Note 13 Pro+, Note 14, Note 14 Pro, Note 14 Pro+
Redmi 9, 9 Prime, 9 Power, 9 Activ, 10, 10A, 10C, 10 Prime, 10 5G, 11 Prime, 12, 12C, 13, 13C, 13C 5G, 14C, A3
Redmi K20, K20 Pro, K30, K30 Pro, K40, K40 Pro, K50, K50 Pro, K60, K60 Pro, K70, K70 Pro
Poco F1, F2 Pro, F3, F3 GT, F4, F4 GT, F5, F5 Pro, F6, F6 Pro, X2, X3, X3 NFC, X3 Pro, X4 Pro 5G, X5, X5 Pro, X6, X6 Pro, M2, M2 Pro, M3, M3 Pro, M4 Pro, M4 Pro 5G, M5, M5s, M6 Pro, C3, C31, C40, C50, C51, C55, C61, C65, C75
Mi 8, Mi 8 Lite, Mi 8 Pro, Mi 9, Mi 9 Lite, Mi 9 SE, Mi 9T, Mi 9T Pro, Mi 10, Mi 10 Lite, Mi 10 Pro, Mi 10T, Mi 10T Pro, Mi 10T Lite, Mi 11, Mi 11 Lite, Mi 11 Lite 5G, Mi 11 Pro, Mi 11 Ultra, Mi 11i, Mi 11X, Mi 11X Pro, Mi Note 10, Mi Note 10 Lite, Mi Note 10 Pro, Mi Mix 2S, Mi Mix 3, Mix 4
Xiaomi 12, 12 Lite, 12 Pro, 12S, 12S Pro, 12S Ultra, 12T, 12T Pro, 12X, 13, 13 Lite, 13 Pro, 13 Ultra, 13T, 13T Pro, 14, 14 Pro, 14 Ultra, 14T, 14T Pro, 15, 15 Pro, 15 Ultra
Xiaomi Pad সিরিজের ফোন-সাইজ মডেল বাদে ট্যাবলেটেও একই নিয়ম (Snapdragon মডেল = arm64)

### arm32 (OLD-PHONES)
Redmi 3, 3S, 3 Pro, 4, 4A, 4X, 5, 5 Plus, 5A, 6, 6A, 6 Pro, 7, 7A, 8A, 8A Dual, Go, Redmi Note 3, Note 4, Note 4X, Note 5A, Note 5A Prime, Redmi S2, Y1, Y1 Lite, Y2, Y3
Mi 4, Mi 4i, Mi 4c, Mi 5 (কিছু build), Mi Max, Mi Max 2 (কিছু build), Mi A1 (কিছু build)

## Vivo / iQOO

### arm64 (NEW-PHONES)
Vivo V11, V11 Pro, V15, V15 Pro, V17, V17 Pro, V19, V20, V20 SE, V20 Pro, V21, V21e, V21 5G, V23, V23e, V23 Pro, V25, V25e, V25 Pro, V27, V27e, V27 Pro, V29, V29e, V30, V30 Pro, V40
Vivo Y20, Y20i, Y20s, Y21, Y21s, Y21T, Y22, Y22s, Y30, Y30i, Y33s, Y33T, Y35, Y50, Y51, Y51A, Y53s, Y55, Y56, Y73, Y75, Y77, Y78, Y100, Y100A, Y200
Vivo X50, X50 Pro, X60, X60 Pro, X70, X70 Pro, X80, X80 Pro, X90, X90 Pro, X100, X100 Pro, X200, X200 Pro
iQOO Z3, Z5, Z6, Z6 Pro, Z7, Z7 Pro, Z9, Neo 3, Neo 5, Neo 6, Neo 7, Neo 9 Pro, iQOO 7, 9, 9 Pro, 9T, 11, 12, 13

### arm32 (OLD-PHONES)
Vivo Y11, Y12 (কিছু build), Y15 (2019-এর আগের), Y53, Y53i, Y55, Y55s, Y65, Y66, Y67, Y69, Y71, Y71i, Y81, Y81i, Y83, Y83 Pro, Y90, Y91, Y91C, Y91i, Y93, Y95, V5, V5s, V5 Lite, V7, V7+, V9 Youth, X21 (কিছু build)

## Oppo / Realme / OnePlus

### arm64 (NEW-PHONES)
Oppo A52, A53, A54, A55, A57 (2022), A58, A72, A74, A76, A77, A78, A79, A92, A94, A95, A96, A97, A98, A38, A18, A59 (2023)
Oppo F15, F17, F17 Pro, F19, F19 Pro, F19 Pro+, F21 Pro, F21s Pro, F23, F25 Pro, F27 Pro+
Oppo Reno, Reno 10x Zoom, Reno 2, Reno 2Z, Reno 2F, Reno 3, Reno 3 Pro, Reno 4, Reno 4 Pro, Reno 5, Reno 5 Pro, Reno 6, Reno 6 Pro, Reno 7, Reno 7 Pro, Reno 8, Reno 8 Pro, Reno 8T, Reno 10, Reno 10 Pro, Reno 10 Pro+, Reno 11, Reno 11 Pro, Reno 12, Reno 12 Pro
Oppo Find X2, X2 Pro, X3, X3 Pro, X5, X5 Pro, X6, X6 Pro, X7 Ultra, X8, X8 Pro, K10, K11, K12
Realme 5 Pro, 5i (কিছু), 6, 6 Pro, 6i (কিছু), 7, 7 Pro, 7i (কিছু), 8, 8 Pro, 8 5G, 8s, 8i, 9, 9 Pro, 9 Pro+, 9 5G, 9i, 9 SE, 10, 10 Pro, 10 Pro+, 11, 11 Pro, 11 Pro+, 11x, 12, 12 Pro, 12 Pro+, 12x, 13 Pro, 13 Pro+
Realme Narzo 10, 10A (কিছু), 20, 20 Pro, 30, 30 Pro, 30A (কিছু), 50, 50 Pro, 50A (কিছু), 50i (কিছু), 60, 60x, N53, N55, N65
Realme C25, C25s, C25Y, C31, C33, C35, C53, C55, C61, C63, C65, C67, C75
Realme X, X Lite, X2, X2 Pro, X3, X3 SuperZoom, X7, X7 Pro, X7 Max, X50, X50 Pro, XT, GT, GT Neo, GT Neo 2, GT Neo 3, GT 2, GT 2 Pro, GT 5, GT 6, GT Master
OnePlus 5, 5T, 6, 6T, 7, 7 Pro, 7T, 7T Pro, 8, 8 Pro, 8T, 9, 9 Pro, 9R, 9RT, 10 Pro, 10R, 10T, 11, 11R, 12, 12R, 13, Nord, Nord 2, Nord 2T, Nord CE, Nord CE 2, Nord CE 2 Lite, Nord CE 3, Nord CE 3 Lite, Nord CE 4, Nord 3, Nord 4, Nord N10, Nord N20, Nord N30

### arm32 (OLD-PHONES)
Oppo A37, A37f, A57 (2016), A71, A71k, A83, A1k, A3s, A5s, A5 2020 (কিছু build), A9 2020 (কিছু build), A11k, A12, A12e, A15 (কিছু build), A15s (কিছু), F1, F1s, F3, F5, F5 Youth, F7 (কিছু build), F9 (কিছু build), F11 (কিছু build)
Realme C1, C2, C2s, C3 (কিছু build), C11 (2020, কিছু build), C12 (কিছু), C15 (কিছু), Realme 1, 2, 2 Pro (কিছু), 3 (কিছু build), 3i (কিছু), 5 (কিছু build), U1

## Infinix / Tecno / Itel

### arm64 (NEW-PHONES)
Infinix Hot 10, Hot 10S, Hot 10T, Hot 11, Hot 11S, Hot 11 Play (কিছু), Hot 12, Hot 12i, Hot 12 Play, Hot 12 Pro, Hot 20, Hot 20i, Hot 20 Play, Hot 20S, Hot 30, Hot 30i, Hot 30 Play, Hot 40, Hot 40i, Hot 40 Pro
Infinix Note 10, Note 10 Pro, Note 11, Note 11 Pro, Note 11S, Note 12, Note 12 Pro, Note 12 VIP, Note 30, Note 30 Pro, Note 30 VIP, Note 40, Note 40 Pro
Infinix Zero 8, Zero X, Zero X Pro, Zero 20, Zero 30, Zero 40, Smart 6 Plus, Smart 7 (কিছু), Smart 8, Smart 8 Plus, GT 10 Pro, GT 20 Pro
Tecno Spark 7 Pro, Spark 8, Spark 8C, Spark 8P, Spark 8 Pro, Spark 8T, Spark 9, Spark 9 Pro, Spark 9T, Spark 10, Spark 10C, Spark 10 Pro, Spark 20, Spark 20C, Spark 20 Pro, Spark 20 Pro+, Spark 30
Tecno Camon 16, Camon 16 Pro, Camon 17, Camon 17P, Camon 17 Pro, Camon 18, Camon 18P, Camon 18 Pro, Camon 19, Camon 19 Neo, Camon 19 Pro, Camon 20, Camon 20 Pro, Camon 30, Camon 30 Pro
Tecno Pova, Pova 2, Pova 3, Pova 4, Pova 4 Pro, Pova 5, Pova 5 Pro, Pova 6, Pova Neo, Pova Neo 2, Phantom X, Phantom X2, Phantom X2 Pro, Pop 7 Pro

### arm32 (OLD-PHONES)
Infinix Hot 4, Hot 4 Pro, Hot 5, Hot 5 Lite, Hot 6, Hot 6 Pro, Hot 6X, Hot 7, Hot 7 Pro, Hot 8, Hot 8 Lite, Hot 9 Play, Hot 10 Play (কিছু build), Hot 10 Lite, Hot S3, Hot S4, Hot S5, Hot S5 Pro (কিছু)
Infinix Smart 2, Smart 2 HD, Smart 3, Smart 3 Plus, Smart 4, Smart 4c, Smart 5, Smart 5A, Smart 6, Smart 6 HD, Smart 7 HD, Note 4, Note 4 Pro, Note 5, Note 5 Stylus, Note 6, Note 7 Lite
Tecno Spark 2, Spark 3, Spark 3 Pro, Spark 4, Spark 4 Air, Spark 4 Lite, Spark 5, Spark 5 Air, Spark 5 Pro, Spark 6, Spark 6 Air, Spark 6 Go, Spark 7, Spark Go 2020, Spark Go 2021
Tecno Camon 11, Camon 11 Pro, Camon 12, Camon 12 Air, Camon 12 Pro, Camon 15, Camon 15 Air, Camon 15 Premier, Pop 2, Pop 2F, Pop 3, Pop 4, Pop 5, Camon i, Camon i2
Itel A44, A44 Pro, A46, A47, A48, A49, A52, A55, A56, A56 Pro, A57, A58, A58 Pro, A60, A70 (কিছু), P33, P33 Plus, P36, P36 Pro, P37, P38, P40, Vision 1, Vision 1 Pro, Vision 2, S16, S17

## Google / Nokia / Motorola / অন্যান্য

### arm64 (NEW-PHONES)
Google Pixel 2, 2 XL, 3, 3 XL, 3a, 3a XL, 4, 4 XL, 4a, 4a 5G, 5, 5a, 6, 6 Pro, 6a, 7, 7 Pro, 7a, 8, 8 Pro, 8a, 9, 9 Pro, 9 Pro XL, Fold
Nokia 5.3, 5.4, 6.2, 6.3, 7.2, 7 Plus, 8.1, 8.3 5G, 8 Sirocco, 9 PureView, G10 (কিছু), G20, G21, G22, G50, G60, X10, X20, XR20, XR21, C22, C32, C31 (কিছু)
Motorola Moto G8, G8 Play (কিছু), G8 Plus, G8 Power, G9, G9 Play, G9 Plus, G9 Power, G10, G20, G22, G30, G31, G32, G41, G42, G51, G52, G53, G54, G60, G62, G71, G72, G73, G82, G84, G85, Moto E13 (কিছু), E20 (কিছু), E32, E40, Edge, Edge+, Edge 20, Edge 20 Pro, Edge 30, Edge 30 Pro, Edge 40, Edge 40 Pro, Edge 50, Edge 50 Pro, Razr 2019, Razr 5G, Razr 40, Razr 40 Ultra, One Vision, One Action, One Hyper, One Fusion, One Fusion+
Sony Xperia XZ1, XZ2, XZ2 Compact, XZ2 Premium, XZ3, Xperia 1, 1 II, 1 III, 1 IV, 1 V, 1 VI, Xperia 5, 5 II, 5 III, 5 IV, 5 V, Xperia 10, 10 II, 10 III, 10 IV, 10 V, 10 VI, Xperia Pro, Pro-I
Asus Zenfone 5, 5Z, 6, 7, 7 Pro, 8, 8 Flip, 9, 10, 11 Ultra, Max Pro M2, ROG Phone, ROG Phone 2, ROG Phone 3, ROG Phone 5, ROG Phone 5s, ROG Phone 6, ROG Phone 7, ROG Phone 8, ROG Phone 9
Huawei Nova 5T, Nova 7, Nova 7 SE, Nova 7i, Nova 8, Nova 8 SE, Nova 8i, Nova 9, Nova 9 SE, Nova 10, Nova 10 SE, Nova 11, Nova 11i, Nova Y70 (কিছু), Y9a, Y9s, P30, P30 Pro, P30 Lite (কিছু), P40, P40 Pro, P40 Lite, Mate 20, Mate 20 Pro, Mate 30, Mate 30 Pro, Mate 40 Pro
Honor 8X (কিছু build), 9X, 9X Pro, 10, 10 Lite (কিছু), 20, 20 Pro, View 20, 30, 50, 70, 90, 90 Lite, X7, X7a (কিছু), X8, X8a, X9, X9a, X9b, Magic 4, Magic 5, Magic 5 Pro, Magic 6 Pro
Nothing Phone 1, Phone 2, Phone 2a, Phone 2a Plus, Phone 3a, CMF Phone 1
Lenovo K12, K13, K14 Plus, Legion Duel, Legion Y70, Legion Y90
ZTE Axon 10 Pro, Axon 11, Axon 20, Axon 30, Axon 30 Ultra, Axon 40 Ultra, Blade A7 (2020+, কিছু), Blade V30, Blade V40, Nubia Red Magic 3, 5G, 6, 7, 8 Pro, 9 Pro, 10 Pro
Walton Primo RX8, RX8 Mini, RX9, RX10, NEXG N6, NEXG N9, NEXG N25, Primo S8, Primo S8 Mini, Primo ZX4
Symphony Z60, Z60 Plus, Z70, Z80, i80, i85 (কিছু), Innova 20, Innova 30

### arm32 (OLD-PHONES)
Google Pixel (1st gen), Pixel XL, Nexus 5X, Nexus 6P (কিছু build)
Nokia 2, 2.1, 2.2, 3, 3.1, 3.1 Plus, 3.2, 4.2, 5, 5.1, 5.1 Plus, 6, 6.1 (কিছু), 6.1 Plus, 7.1, C1, C2, C3, C10, C20, 1, 1 Plus, 1.3, 1.4
Motorola Moto C, C Plus, E4, E4 Plus, E5, E5 Play, E5 Plus, E6, E6 Play, E6 Plus, E6s, E7 (কিছু), E7 Power (কিছু), G5, G5 Plus, G5S, G6 Play, G6 (কিছু), G7 Play, G7 Power (কিছু), G7 (কিছু), One (কিছু), One Power (কিছু)
Sony Xperia XZ, XZ Premium (কিছু), X Compact, XA, XA Ultra, XA1, XA1 Ultra, XA2 (কিছু), L1, L2, L3
Huawei Y5 (2018), Y5 (2019), Y5p, Y6 (2018), Y6 (2019), Y6p, Y7 (2018), Y7 (2019), Y9 (2019) (কিছু), P Smart, P Smart 2019, P10 Lite, P20 Lite, Honor 7A, 7C, 7S, 8A, 8S, 9 Lite, 9N
Lenovo K8, K8 Note, K9, A5, A6 Note, K10 Note (কিছু)
ZTE Blade A3, A5 (2019), A7 (2019), L8, V9, V9 Vita
LG K8, K10, K20, K30, K40, K41s (কিছু), K50, Q6, Q7, Q60, Stylo 4, Stylo 5
HTC Desire 12, 12+, 19+ (কিছু), U11 Life (কিছু), U12 Life
Walton Primo E8, E9, E10, F8, F9, G8, G9, H6, H7, H8, H9, NF4, NH4, Primo D9, Primo EF8, Primo EM2, Primo F10
Symphony i10, i15, i20, i25, i30, i50, i60, i65, i68, i70, i75, i90, i95, i97, Z10, Z15, Z20, Z25, Z30, Z33, Roar V150, P9, V75, V98, W125, W68
Karbonn, Lava, Micromax-এর 2019-এর আগের প্রায় সব বাজেট মডেল (doubt হলে universal)

---

*এই তালিকায় শুধু ব্যাপকভাবে বিক্রি হওয়া মডেলগুলো আছে। আপনার মডেল না থাকলে
চিন্তা নেই — **universal** ফাইলটা ডাউনলোড করুন, ওটা Android 6.0+ সব ফোনেই চলে।
অথবা repo-র লিংক + আপনার মডেল যেকোনো AI-কে দিন, বলে দেবে কোনটা নেবেন
(`DEVICE_GUIDE.md`-তে নিয়ম দেওয়া আছে)।*
