# Quiet Please 2.4 tanıtım videosu: plan

Tarih: 2026-12-21. Konuşma yok; sadece müzik, altyazı ve efekt. Yeni özellikler: 2.2 kayıtlı listeler, 2.3.1 özelleştirme, 2.4.0 oynatıcı güncellemesi.

## Araştırmadan çıkanlar

- İlk 2-3 saniye karar anıdır. İlk karede hem görüntü hem yazı bir şey söylemeli. Ses kapalı izlenince de anlaşılmalı.
- Seslendirme yoksa anlatıcı yazıdır. Kısa, kalın, okunaklı yazılar (2-5 kelime), her özellik için tek fikir. Altyazıyla aynı şeyi söyleyen ikinci bir animasyonlu yazı koyma, ekran kalabalıklaşır.
- Kesmeler müziğin vuruşuna oturmalı. Geçişlerde whoosh, zoom ve kısa efekt sesleri akışı canlı tutar.
- Önce sonucu göster, sonra nasıl yapıldığını. "Problem, çözüm, sonuç" sırası.
- Shorts için 25-35 sn, Reels için 15-30 sn iyi. Ölü an olmasın, sonu başa bağlanabilsin (tekrar izleme).
- Sonda net çağrı: nereden indirilir.
- Müzik lisansı: YouTube Ses Kitaplığı parçaları Content ID ile talep edilmiyor. Mixkit müziği YouTube ve reklamda serbest ama Content ID güvencesi yok.

## Kurallarımız (eski kararlar)

- Videoda modun gerçek arayüzü görünür. Modun özelliğini taklit eden kart veya grafik çizilmez. Yazı, zoom, geçiş ve efekt serbest.
- Kamera sabit, Solas shader. Panel manzaranın üstünde açılır.

## Kullanıcı kararları (2026-12-21)

- Kapanış kartında sadece CurseForge yazar.
- Bütün yazılar İngilizce.
- Mekan yeni, ama önemli değil: video neredeyse tamamen menülerden oluşur. Manzara sadece açılışta, popup ve ekrandaki şarkı yazısı sahnelerinde ve panelin arkasında görünür.
- Seçilen mekan: karlı dağ yamacı, gün doğumu (soğuk mavi ve beyaz tonlar, panel temalarının renkleri üstünde iyi okunur; eski kiraz ve gün batımı videosundan da net ayrılır). Hareket eden canlı yok, gökyüzü açık, zaman donuk. Kısa bir tarama (`record.ps1` tarama modu) ile 3-4 aday yerden biri seçilir.
- Kapanış kartı kalır (kullanıcı çok sevmişti), sadece metin güncellenir.
- Emoji yok.

## Müzik

Tek, enerjik, temiz bir parça (110-128 BPM, net vuruşlu, lofi-house veya chill electro). Videonun bütün kurgusu bu parçanın vuruşlarına göre yapılır.

Öneri: parça oyunun içinde modun kendisi tarafından çalınsın (2.1'de eklenen MP3 desteğiyle "Kendi müziğin" olarak). Böylece:

- Seek bar sürüklenince müzik gerçekten o noktaya atlar, popup gerçekten bu şarkının adını gösterir.
- Videonun müziği aynı zamanda modun demosu olur.

Kaynak seçenekleri:

1. YouTube Ses Kitaplığı (önerilen): Content ID sorunu yok. Kanal hesabıyla Studio'dan indirilir.
2. Mixkit müziği: lisans uygun, ama talep gelme ihtimali sıfır değil.
3. Kendi ürettiğimiz parça (bad-song.py gibi numpy ile): lisans sorunu hiç yok, ama kalite riski var.

## Hikaye ve zaman çizelgesi (16:9 ana video, yaklaşık 42 sn)

Her satır müzikteki bir bölüme denk gelir. Süreler 120 BPM için (1 ölçü = 2 sn).

| Zaman | Müzik | Görüntü | Yazı | Efekt |
|---|---|---|---|---|
| 0.0-2.0 | Girişin ilk vuruşu | Panel açık; tema her vuruşta değişir (Amber, Ocean, Rose, Forest), çok hızlı | "Make it yours." | Her tema değişiminde hafif flaş ve pop sesi |
| 2.0-4.0 | Giriş | Karlı dağ manzarası, popup sağda belirir (parçanın adıyla) | "Quiet Please 2.4" | Logo darbesi, yavaş içeri itme |
| 4.0-10.0 | Bölüm 1 | Seek bar: Now playing altındaki çubuk sürüklenir, müzik gerçekten ileri atlar, sonra geri | "Jump anywhere in the song" | Çubuğa 2.5x zoom, atlama anında kısa scratch, zaman yazısı net görünsün |
| 10.0-16.0 | Bölüm 1 | Tema listesi açılır, fareyle üstünden geçince önizleme değişir, en altta Custom, renk çarkıyla çerçeve rengi seçilir | "Themes. Or your own colors." | Listeye zoom, renk çarkı dönerken hafif swoosh |
| 16.0-22.0 | Bölüm 2 (drop) | Popup düzenleyici: kart taşınır, köşeden büyütülür, şarkı adı tıklanıp renklendirilir, Test butonu popup'ı bir kez oynatır | "Style the song popup" | Vuruşa oturan kesmeler, Test anında zoom out |
| 22.0-27.0 | Bölüm 2 | Şarkı resmi: paneldeki ikon tıklanır, eşya ızgarasında aranır (ör. disk, elmas), seçilir, popup'ta görünür | "Any item as a song picture" | Seçilen ikona zoom ve pop sesi |
| 27.0-31.0 | Bölüm 2 | Song on screen: HUD'da küçük "♪ şarkı · mod" yazısı, renk butonundan rengi değişir | "Now playing, always on screen" | Yazıya yumuşak zoom |
| 31.0-35.0 | Ara | Kayıtlı listeler: Calm, Building, Combat arasında oklarla geçiş, Play | "Playlists for every mood" | Her geçişte kısa whoosh |
| 35.0-37.0 | Ara | Alt+Tab ayarı: Lower music seçilir, oyun dışına çıkınca müzik kısılır (ses gerçekten düşer) | "Alt+Tab? Music steps back." | Kısılma anında müziği de kısarız (gerçek davranış) |
| 37.0-42.0 | Final | Kapanış kartı | "Free on CurseForge" ve sürümler (Fabric, Forge, NeoForge, 1.18.2 - 26.4.1) | Logo darbesi, müzik son vuruşta biter |

Notlar:

- Menu button ekranı, Feedback butonu ve kısa metinler videoya girmiyor: görsel olarak zayıf, süreyi uzatır.
- 2.4.0 sadece CurseForge'da, bu yüzden kapanış kartında sadece CurseForge yazar.
- Menü sahnelerinde panel ekranın çoğunu kaplar; zoom'lar panelin içindeki kontrole iner. Manzara bu sahnelerde sadece panelin kenarlarında görünür.

## Dikey kesim (9:16 Shorts ve Reels, yaklaşık 28 sn)

Aynı kayıttan. Sıra: tema hook (2 sn), seek bar, tema listesi ve Custom, popup düzenleyici, şarkı resmi, kapanış. Kayıtlı listeler ve Alt+Tab çıkar. Sonu başa bağlanır (son vuruş ilk tema değişimine oturur, tekrar izlemeye uygun). Yazılar Shorts arayüzünün üstünde güvenli alanda.

## Altyazı ve yazı stili

- Kalın sans-serif, beyaz, ince koyu gölge. Vurgu kelimesi tek renk (modun yeşil tonu), diğerleri beyaz.
- Her yazı vuruşta gelir: 0.15 sn içinde aşağıdan kayarak ve hafif büyüyerek girer, vuruşta çıkar. Kelime kelime değil, satır satır.
- En fazla 5 kelime, ekranda en az 1.2 sn.
- 16:9'da alt üçte birlik kısımda, panel sahnelerinde panelin üstünü kapatmayacak yerde. Yazı yeri `marks.txt`'teki panel konumuna göre seçilir.

## Efektler (sadece kurguda, mod taklidi yok)

- Sanal kamera: gerçek arayüze anahtar kareli zoom (edit-2.1.py'deki `cam` sistemi), her zoom vuruşta başlar, 0.3-0.5 sn yumuşak geçiş.
- Geçişler: vuruşta kesme; bölüm değişimlerinde whoosh ile hızlı kaydırma veya zoom geçişi; drop'ta kısa beyaz flaş.
- Ses efektleri: mevcut Mixkit dosyaları (whoosh, swoosh, pop, zoom-impact, logo-impact, riser). Drop öncesi riser. Tıklama sesleri müziğin 4 dB üstünde kalacak şekilde (eski ayar).
- Renk: hafif kontrast ve doygunluk artışı, kenarlarda hafif karartma (vinyet).
- Hız: panelde fare hareketleri 1.3-1.5x hızlandırılabilir; tıklamalar asla kesilmez.

## Kayıt hazırlığı (oyun içi)

- Dal: mc/26.1.2 (2.4.0 burada), Fabric, Iris + Sodium + Solas, yeni mekan (karlı dağ, gün doğumu) için yeni tohum ve kamera.
- PromoDirector'a yeni zaman çizelgesi: kayıtlı listeler (Calm, Building, Combat), müzik parçası kendi şarkı olarak, birkaç şarkıya önceden resim, tema geçişleri, popup düzenleyici adımları, Custom tema, Alt+Tab. Fare hareketleri yumuşak ve yavaş (sonra kurguda hızlanır).
- Arayüz ölçeği 3 veya popup yüzde 180-200, telefonda okunsun diye.
- Hover tooltip'leri kayıtta görünmesin.
- Ses: kurguda müzik oyundan değil doğrudan dosyadan gelir; oyun kaydı sadece senkron ve tıklama sesleri için. Seek bar ve Alt+Tab anlarında müzik dosyası, oyundaki konuma göre aynı noktadan kesilir (marks.txt'e oyun içindeki şarkı konumu yazılır).

## Kurgu hattı

- Yeni `promo/recorder/edit-2.4.py`: edit-2.1.py'den türer, ses katmanı çıkar. Vuruş haritası (`beats.txt`, parçadan otomatik çıkarılır, elle düzeltilir), sahne kesmeleri vuruşlara yapışır.
- `mix.py`: müzik + efekt + tıklama, ses yok, ducking yok. Hedef -16 LUFS, tepe -1 dBFS.
- Çıktılar: `promo-2.4-16x9.mp4`, `promo-2.4-9x16.mp4`, 720p önizlemeler. 1080p60.
- Kapak resmi: renk çarkı ve tema listesi açık panel, büyük yazı "2.4 Player Update".

## Adımlar

1. Müzik parçasını seç (kullanıcı onayı). BPM ve vuruş haritası çıkar.
2. Kurguyu önce animatik olarak yap: müzik + yazılar + eski kayıtlardan yer tutucu görüntü. Kullanıcıya göster, zamanlamayı onaylat.
3. PromoDirector'a 2.4 zaman çizelgesini yaz, derle, kısa bir deneme kaydı (ekranı yaklaşık 3 dk kaplar, önce sor).
4. Tam kayıt, kareleri ve senkronu kontrol et.
5. edit-2.4.py ile iki kesimi çıkar, ses seviyesini ölç, önizlemeleri gönder.
6. Geri bildirime göre düzelt. Yükleme (YouTube, Shorts, Reels, mod sayfaları) ayrı karar.

## Açık sorular

- Müzik: YouTube Ses Kitaplığı mı, Mixkit mi, kendi ürettiğimiz parça mı? (Kapanış, dil ve mekan 2026-12-21'de karara bağlandı, yukarıda.)

## Müzik ve ölçü planı (2026-12-21)

Seçilen parça: Club Love - Everet Almond (YouTube Ses Kitaplığı, atıf gerekmez), 104-105 BPM, 1 ölçü 2.286 sn. Dosya `promo/music/` içinde (git'e girmez), vuruşlar `promo/music/scan/Club Love - Everet Almond - beats.txt`.

Video parçanın 52. ölçüsünden (119.40 sn) başlar: 52-53 yumuşak geçiş, 54'te drop, 62'de daha güçlü bölüm. 19 ölçü, 43.4 sn.

| Ölçü | Zaman | Sahne | Yazı |
|---|---|---|---|
| 1 | 0.00 | Tema değişimi, her vuruşta bir tema | Make it yours. |
| 2 | 2.29 | Karlı dağ, popup; riser drop'a çıkar | Quiet Please 2.4 |
| 3-5 | 4.57 | Seek bar (drop, flaş). 4. ölçüde müzik parçanın 66. ölçüsüne atlar, 5. ölçüde geri | Jump anywhere in the song |
| 6-8 | 11.43 | Tema listesi, sonra Custom ve renk çarkı | Pick a theme / Or mix your own colors |
| 9-11 | 18.29 | Popup düzenleyici; 11. ölçüde (güçlü bölüm) Test, flaş | Style the song popup / Test it in one click |
| 12-13 | 25.14 | Şarkı resmi | Any item as a song picture |
| 14 | 29.71 | Song on screen | Now playing, always on screen |
| 15-16 | 32.00 | Kayıtlı listeler | Playlists for every mood |
| 17 | 36.57 | Alt+Tab, 3. vuruşta müzik 12 dB kısılır | Alt+Tab? Music steps back. |
| 18-19 | 38.86 | Kapanış kartı, son ölçüde müzik söner | Quiet Please / Free on CurseForge |

Animatik: `promo/recorder/animatic-2.4.py` (venv python -I) `promo/videos/animatic-2.4/animatic-2.4-16x9.mp4` dosyasını yapar. Görüntüler yer tutucu; yazı stili, efekt sesleri ve kesmeler son halindeki gibi.

## Edit türleri (2026-12-21, kullanıcı daha çok edit istedi)

Araştırmada öne çıkanlar: vuruşa oturan hız değişimi (velocity), glitch ve RGB ayrışması, whip pan ve kaydırma geçişleri, 3B eğim, maske ile açılış, bölünmüş ekran, hareketli yazı, sarsıntı. Her sahneye bir tane, hepsi müzik vuruşunda; hiçbiri mod özelliği taklit etmez, sadece gerçek görüntünün nasıl geldiğini değiştirir.

| Sahne | Edit | Son videoda nasıl |
|---|---|---|
| Açılış | Üst üste atılan kartlar: her tema görüntüsü dönerek uçar, öncekinin üstüne düşer, gölge ve küçük sarsıntı | Dört temanın gerçek panel görüntüsü kart olarak (ffmpeg overlay + rotate) |
| Başlık | Kelime kelime yazı: Quiet, Please, 2.4 her vuruşta bulanıktan netleşir, 2.4'te sarsıntı; manzarada yavaş yakınlaşma | ASS yazısı, gerçek manzara |
| Seek bar | Drop'ta bulanık büyük zoom'dan netleşme ve flaş; çubukta vuruşla atan yeşil parıltı; atlamalarda hız izli kayma (velocity) ve RGB ayrışması | Sanal kamera zoom, parıltı ASS, kayma ve RGB ffmpeg |
| Temalar | Sağdan whip pan ile giriş; Custom'a geçerken içinden geçen zoom (zoom through) | Gerçek görüntüyle aynı hareketler |
| Popup | 3B eğik açıdan düzleşerek gelme; Test'te flaş, geri zoom ve sarsıntı | perspective filtresi |
| Şarkı resmi | İkonun yerinden büyüyen daire maskesiyle açılış; sonra ikona spot ışığı | Maske ve karartma |
| Song on screen | Arkada kocaman içi boş "NOW PLAYING" yazısı kayar, manzara yakınlaşır (parallax) | ASS yazısı |
| Kayıtlı listeler | Bölünmüş ekran: Calm, Building, Combat sütunları vuruşlarla yukarıdan düşer, sonra Building tam ekrana açılır | Listelerin gerçek görüntüleri kırpılarak |
| Alt+Tab | Glitch (RGB ayrışması ve tarama çizgisi), sonra ekran kararır, müzik kısılır | ffmpeg |
| Kapanış | Logo ve sarsıntı, eski kart düzeni | Aynı |
