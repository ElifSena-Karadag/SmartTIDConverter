BU ZIP NASIL AÇILIR?

1) Zipi çıkar.
2) Android Studio > Open seç.
3) Direkt bu klasörü seç:
   SesliCeviriUygulamasi

Bu sürümde assets içine ekli dosyalar:
- app/src/main/assets/sign_model.tflite
- app/src/main/assets/labels.txt
- app/src/main/assets/hand_landmarker.task

Kamera akışı:
- Ön kamera açılır.
- MediaPipe iki eli landmark'a çevirir.
- 60 frame dolunca sign_model.tflite çalışır.
- Hareket bitince/sabitlenince kelime Cümle alanına eklenir.
- Yeni hareket için tekrar dinlemeye geçer.
- Cümleyi Temizle butonu cümleyi sıfırlar.

Android Studio'da açınca önce Gradle Sync bitmesini bekle, sonra Run'a bas.
