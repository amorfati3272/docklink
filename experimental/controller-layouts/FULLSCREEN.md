# Tam ekran kontrolcü deneyi

Bu klasör Gradle modüllerinin dışındadır. AI Studio için kaynak ve uygulama yaması içerir. Mevcut APK davranışı değişmez.

Xbox, Nintendo ve DualSense için Control ve Stream tercihleri ayrı tutulur. Platformer menüde Retro düzenini açar. Move ile konumu sürükle, Done ile oyuna dön. Reset sadece seçili düzeni sıfırlar. Legacy eski makro ve ayar paneline döner. Stream tuşları yarı saydamdır ve orta alanı açık bırakır. Racing Wheel vitesleri 7–13 numaralı düğmeleri kullanır. N seçimi vitesi bırakır. Flight Stick hassas modu üç eksenin çıkışını yarılar. Button Box 720 dp ve üzerinde 8 sütuna geçer.

## Yalnızca ileride entegrasyon istendiğinde

Depo kökünde git apply --check experimental/controller-layouts/integration/fullscreen.patch çalıştır. Yama 3fdb3876 sürümündeki iki Compose dosyasını hedefler. Entegrasyon kopyasında yamayı uygula ve bu klasördeki src/FullscreenLayout.kt ile src/ControllerLayouts.kt dosyalarını birlikte app/src/main/java/com/example/experimental/controller altına kopyala. Aktif core-controller modelinin paketi farklıdır. Kalıcı entegrasyon öncesi tek modelde birleştir.

Geometri denetimi için iki kaynak dosyasıyla tests/LayoutChecks.kt dosyasını kotlinc ile derleyip main fonksiyonunu çalıştır. Cihazda çoklu dokunma, düzen değiştirirken basılı tuşların bırakılması, Legacy dönüşü, video üstü dokunma geçişi ve HID vites eşlemesi doğrulanmalı. Özel paneller mevcut taşıma ve profil desteğine bağlıdır.
