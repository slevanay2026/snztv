SANAZ - Firestick / Android TV canlı TV uygulaması

APK üretmek için:
1) Android Studio'yu aç -> Open -> bu klasörü seç (Sanaz). Gradle sync bitsin.
2) Build > Build APK(s)  -> app/build/outputs/apk/debug/app-debug.apk
3) Firestick'e "Downloader" uygulamasıyla ya da adb ile yükle:
   adb connect <firestick-ip>:5555 ; adb install app-debug.apk
   (Firestick: Ayarlar > Benim Fire TV > Geliştirici Seçenekleri > Bilinmeyen kaynaklar: Açık)

Kanal listesini değiştirmek için: app/src/main/assets/playlist.m3u dosyasını yenisiyle değiştir, tekrar APK üret.

Kumanda:
 Liste açıkken: Yukarı/Aşağı = kanal seç, Sol/Sağ = kategori değiştir, Tamam = izle
 Tam ekranda:   Yukarı/Aşağı = kanal değiştir, Tamam/Sol/Sağ/Geri = listeyi aç
 Listede Geri = çıkış

GitHub ile derleme (bilgisayarsız):
1) github.com'da yeni bir depo (repository) oluştur.
2) "Add file > Upload files" ile bu klasörün İÇİNDEKİ her şeyi yükle (.github klasörü dahil) ve Commit et.
3) Üstte "Actions" sekmesi > "APK Derle" çalışır (3-5 dk). Yeşil tik olunca çalıştırmaya tıkla.
4) En altta "Artifacts" bölümünden Sanaz-APK'yı indir, zip içinden app-debug.apk çıkar.
