# Quiet Please 2.3.1 – özelleştirme güncellemesi (plan)

Bu belge 2.3.1'in planıdır, henüz kod yazılmadı. Altı yeni özelleştirme alanı var:

1. Menü düğmesi ve altındaki "çalan şarkı" yazısı
2. Panel görünümü (tema, saydamlık, satır boyu)
3. Ses seçeneklerinin kaydırıcı olması
4. Oyun ekranında sürekli duran şarkı göstergesi
5. Şarkı bildiriminde renk çarkı ve hex kod, kartın sol üstünden büyütme, sağ üstünden renk paneli
6. Şarkı görsellerini değiştirme (eşya ya da kendi PNG resmi; şarkı başına ve bildirim için tek görsel)

Önce `mc/26.4` dalında yapılıp test edilir, sonra diğer 7 dala taşınır. Yükleme sadece CurseForge'a yapılır
(22 dosya); Modrinth'teki proje hâlâ incelemede olduğu için oraya yüklenmez.

Tüm yeni ayarlar `config/quietplease.json` içindeki `"options"` bölümüne eklenir. Eski dosyalarda bu anahtarlar
yoktur; o zaman varsayılanlar kullanılır ve mod bugünkü gibi görünür. Varsayılanlar 2.3.0'daki görünümle aynıdır,
yani güncelleyen oyuncu hiçbir şeyin değiştiğini görmez, ancak isterse ayarlar.

---

## 1. Menü düğmesi ve yazısı

Bugün: düğme ESC menüsü ve Ayarlar ekranlarında hep sağ üstte (`MenuButton.onInit`, `screen.width - w - 6, 6`).
Altındaki çalan şarkı yazısının rengi sabit yeşil (`NOW_PLAYING_COLOR = 0xFF7EE08A`).

Yeni ayarlar:

| Anahtar | Değerler | Varsayılan |
|---|---|---|
| `menuButtonCorner` | `right_top`, `left_top`, `right_bottom`, `left_bottom` | `right_top` |
| `nowPlayingColor` | `"#RRGGBB"` (renk çarkı + hex, 5. bölüm) | `#7EE08A` (yeşil) |
| `nowPlayingShowMod` | açık / kapalı (yazıda mod adı) | açık |

Yapılacaklar:
- `MenuButton.onInit`: köşeye göre `x`/`y` hesapla. Alt köşelerde düğme ekranın altından 6 piksel yukarıda durur.
- `MenuButton.onRender`: yazı üst köşelerde düğmenin altına, alt köşelerde düğmenin üstüne çizilir. Ayarlar
  ekranlarında (yazı düğmenin yanında) sol köşede yazı düğmenin sağına geçer; başlık yazısına çarpmama kontrolü
  iki yöne göre yapılır.
- Çakışma kontrolü: Ayarlar ve Müzik ve Sesler ekranlarında alt köşelerde vanilla "Bitti" düğmesi ve diğer modların
  düğmeleri olabilir. Seçilen köşe doluysa (ekrandaki widget'larla kesişirse) düğme bir sonraki boş köşeye kayar.
- Ayarlar ekranı "Görünüm" sekmesine bir köşe seçici ve "Yazı rengi" düğmesi eklenir. Düğme, 5. bölümdeki
  çok hafif arka planlı renk seçiciyi (çark, karartma çubuğu, hex alanı) açar; düğmenin üstündeki küçük kare seçili rengi gösterir.

## 2. Panel görünümü

Bugün: ana panel (`QuietPleaseScreen`), çalma listesi (`QuietPlaylistScreen`) ve dinleme geçmişi
(`ListenHistoryScreen`) aynı sabit renkleri kullanıyor (`ACCENT`, `PANEL_BG`, `HEADER_BG`, `ROW_HOVER`, `GOLD`,
`TEXT`, `MUTED` ...). Satır yüksekliği sabit 24 (panel) ve 22 (çalma listesi).

Yeni ayarlar:

| Anahtar | Değerler | Varsayılan |
|---|---|---|
| `panelTheme` | `amber` (bugünkü), `slate` (gri-mavi), `forest` (yeşil), `ocean` (mavi), `rose` (pembe), `mono` (siyah-beyaz) | `amber` |
| `panelOpacity` | 30–100 (%) arka plan koyuluğu | 69 (bugünkü `0xB0`) |
| `panelRowSize` | `compact` (20), `normal` (24) | `normal` |

Yapılacaklar:
- Yeni sınıf `gui/PanelTheme` (enum): her tema `accent`, `accentSoft`, `panelBg`, `headerBg`, `rowHover`,
  `highlight` (bugünkü `GOLD`), `text`, `muted` renklerini taşır. `PLAYING` (yeşil) ve kırmızı "kapalı" rengi
  her temada anlam taşıdığı için sabit kalır.
- Üç ekrandaki `static final int` renkler yerine `PanelTheme.current()` kullanılır. Gradient'ler
  (`0x30E89A3C` gibi elle yazılmış değerler) de temadan türetilir.
- `panelOpacity`, `panelBg` renginin alfa kanalını değiştirir.
- `compact` satırda 16 piksellik ikon sığar (20 − 2×2); yazı satır ortasına göre hizalanır. Liste yeniden
  oluşturulurken `ROW_HEIGHT` ayardan okunur.
- Ayarlar: "Görünüm" sekmesine "Panel görünümü..." düğmesi. Bu düğme, popup ayarları gibi küçük bir alt ekran
  açar: tema, saydamlık kaydırıcısı, satır boyu ve sağda örnek iki satırlık canlı önizleme.

## 3. Ses seçenekleri kaydırıcı

Bugün: `ModOptions` içindeki dört ayar sabit seçeneklerden biri:
- `jukeboxVolume` {100, 25, 0}
- `combatVolume` {100, 60, 30}
- `unfocusedVolume` {100, 30, 0}
- `fadeSeconds` {0, 2, 5}

Yeni hali:

| Anahtar | Aralık | Adım |
|---|---|---|
| `jukeboxVolume` | 0–100 % | 5 |
| `combatVolume` | 0–100 % | 5 |
| `unfocusedVolume` | 0–100 % | 5 |
| `fadeSeconds` | 0–10 sn | 1 |

`noRepeat` ve `favoriteWeight` seçenek düğmesi olarak kalır (sayı anlamı daha az açık, kaydırıcıya gerek yok).

Yapılacaklar:
- `ModOptions.read`: bu dört anahtar `choice(...)` yerine `integer(..., min, max)` ile okunur. Eski dosyadaki
  değerler (25, 60, 30 ...) aralığın içinde olduğu için aynen korunur. 2.3.1'den eski sürüme dönen oyuncuda
  eski kod değeri en yakın seçeneğe yuvarlar; dosya bozulmaz.
- `QuietPleaseSettingsScreen.initBehavior`: dört `choice(...)` düğmesi yerine `GapSlider` benzeri genel bir
  `PercentSlider` / `SecondsSlider` (0 = "Kapalı", 100 = "Değişmez" yazar). Kaydırıcı bırakılınca
  `MusicSettings.applyToPlayingSounds()` çağrılır ki ses hemen değişsin.
- `MusicMixer` bu değerleri zaten yüzde olarak kullanıyor; sadece kontrol edilir, ara değerlerde de doğru çalışmalı.

## 4. Oyun ekranında şarkı göstergesi

Popup sadece şarkı başlarken birkaç saniye görünür. Gösterge ise açıksa sürekli durur: "♪ Şarkı adı · Mod adı".
Şarkı yokken (sessizlik arası) gizlenir ya da "♪ —" yazar (ayar).

Yeni ayarlar:

| Anahtar | Değerler | Varsayılan |
|---|---|---|
| `hudIndicator` | açık / kapalı | kapalı |
| `hudPosition` | `PopupPosition` (6 konum) | `left_top` |
| `hudOffsetX`, `hudOffsetY` | popup kaydırıcılarıyla aynı aralık | 0 |
| `hudScale` | 50–200 % | 100 |
| `hudColor` | `"#RRGGBB"` (renk çarkı + hex) | `#7EE08A` (yeşil) |
| `hudBackground` | `PopupBackground` | `soft` |
| `hudShowMod` | açık / kapalı | açık |
| `hudShowIdle` | sessizlikte de göster | kapalı |

Yapılacaklar:
- Yeni sınıf `gui/HudIndicator`: `GuiMixin`'deki mevcut HUD kancasından (`SongPopup.renderHud` ile aynı yer)
  çizilir. Çizim kodu `SongPopup`'taki arka plan / gölge / ölçek kodunu paylaşır; bunun için ortak kısım küçük
  bir yardımcıya ayrılır.
- Performans: `NowPlaying.find` her karede çağrılmaz. Sonuç 10 tick'te bir yenilenir; parça listesi
  (`MusicLibrary.scan`) sadece kaynak yeniden yüklenince ve oyuna girince yeniden taranır.
- Gizlenme: F1 (HUD kapalı), F3 hata ayıklama ekranı açıkken ve popup aynı köşede görünürken gösterge çizilmez.
- Vanilla HUD ile çakışma: varsayılan sol üst köşe boş. Sağ üstte iksir etkileri, sağ ortada skor tablosu vardır;
  bu konumlar seçilirse kaydırma ayarıyla oyuncu düzeltebilir, ayar ekranındaki ipucu bunu söyler.
- Ayarlar: "Görünüm" sekmesine "Şarkı göstergesi" aç/kapa ve "Gösterge ayarları..." düğmesi. Alt ekran
  `SongPopupSettingsScreen` gibi çalışır, açıkken gösterge canlı önizleme olarak ekranda görünür.
- İsteğe bağlı: göstergeyi açıp kapatan yeni bir tuş (`key.quietplease.hud`, varsayılan atanmamış).

## 5. Şarkı bildirimi: hex renk ve kart üzerinde düzenleme

Bugün: şarkı adı ve mod adı rengi 12 hazır renkten biri (`PopupColor`). Kart ayar ekranında sürüklenebiliyor
(`SongPopupSettingsScreen.mouseDragged` → `SongPopup.placeAt`), boyut ise sadece kaydırıcıyla değişiyor.

Yeni hali:
- Renkler hex koduyla da girilebilir (`#FFC966`). Config'de `popupTitleColor` / `popupModColor` artık
  `"#RRGGBB"` olarak yazılır. Eski dosyadaki `"gold"` gibi adlar okunurken hazır rengin hex karşılığına çevrilir.
  2.3.1'den eski sürüme dönen oyuncuda eski kod tanımadığı değeri varsayılana (altın / bej) çevirir, dosya bozulmaz.
- Karta tıklayınca kart seçilir: beyaz çerçeve çıkar. Renk paneli bu tıklamayla açılmaz.
  - Kartın gövdesinden sürüklemek kartı taşır (bugünkü gibi).
  - Sol üst köşede tek bir büyütme tutamağı vardır. Oradan sürüklemek kartı büyütür ya da küçültür
    (`popupScale`, 50–200, 5'er adım). Sağ alt köşe sabit kalır; sürüklerken üstünde "150%" gibi bir etiket görünür.
  - Sağ üst köşede küçük bir renk düğmesi vardır (dört renkli kare). Renk paneli sadece bu düğmeyle açılıp kapanır.
- Renk paneli kartın üstünde açılır, yer yoksa altında; ekran dışına taşmaz. Panelin çerçevesi yoktur,
  arka planı çok hafiftir (yaklaşık %25 saydam siyah, `0x40000000`, 5 piksel kenar boşluğu). İçinde üç parça durur:
  - Renk çarkı: açı ton (hue), merkeze uzaklık doygunluk.
  - Yanında dikey karartma (parlaklık) çubuğu.
  - Hex kod alanı (`EditBox`, en fazla 7 karakter). Çark ile kod iki yönlü bağlı: çarkta seçilen renk koda,
    yazılan kod çarka anında yansır. Geçersiz kodda alanın çerçevesi ve yazısı kırmızı olur, renk değişmez.
  - Hazır renkler, son kullanılanlar, ayrı renk kutusu ve "Şarkı adı / Mod adı" düğmeleri yoktur.
- Hangi yazının boyanacağı kartın üstünden seçilir: panel açıkken karttaki şarkı adına ya da mod adına tıklamak
  onu seçer, seçili yazının altı çizili görünür. Panel ilk açıldığında şarkı adı seçilidir.
- Kartın dışına tıklamak seçimi ve renk panelini kapatır. Ekrandaki düğmeler (konum, süre, yazı stili ...) aynen
  kalır; "Şarkı rengi" ve "Mod adı rengi" düğmeleri kaldırılır. İpucu yazısı normalde "Kartı sürükle, sol üst
  köşeden büyüt, sağ üstteki düğmeyle rengini değiştir", panel açıkken "Renklendirmek istediğin yazıya tıkla:
  şarkı adı ya da mod adı" olur.

Yapılacaklar:
- `ModOptions`: `popupTitleColor` / `popupModColor` `int` (RGB) olur. `PopupColor` enum'u sadece eski config
  adlarını (`"gold"` ...) hex'e çevirmek için kalır. `drawBackground` içindeki çerçeve rengi de bu `int`'ten okunur.
- `SongPopupSettingsScreen`: seçim durumu, sol üst tutamak ve sağ üst renk düğmesi için `mouseClicked` /
  `mouseDragged` dalları, renk paneli (konum karta göre hesaplanır, ekran dışına taşmaz).
- `SongPopup`: ölçeği sol üstten değiştirip sağ alt köşeyi sabit tutan `resizeFromTopLeft(mouseX, ...)`.
- Renk çarkı dokusu: çark bir kez `NativeImage` üzerine piksel piksel çizilip `DynamicTexture` olarak kaydedilir,
  her karede yeniden hesaplanmaz. Parlaklık değişince doku yeniden üretilir (104×104, ucuz). Parlaklık çubuğu
  `fillGradient` ile çizilir. `NativeImage` / `DynamicTexture` 1.18.2'den 26.4'e kadar her dalda var, ancak
  kayıt ve çizim çağrıları sürüme göre farklı.
- HSV ↔ RGB dönüşümü küçük bir yardımcı sınıfta (`gui/ColorMath`).
- Aynı renk seçici (çark + hex) menü yazısı rengi (1. bölüm) ve şarkı göstergesi rengi (4. bölüm) için de kullanılır; bu yüzden
  ortak bir `gui/ColorPicker` bileşeni olarak yazılır.

## 6. Şarkı görsellerini değiştirme

Bugün: görsel otomatik seçilir (`QuietPleaseScreen.iconFor`): plaklarda plak eşyası, müziklerde nota bloğu,
nota seslerinde çan. Aynı görsel panel listesinde, çalma listesinde, dinleme geçmişinde ve bildirim kartında
kullanılır.

Yeni hali:
- **Şarkı başına görsel.** Panel listesinde bir şarkının ikonuna tıklayınca görsel seçici açılır. Seçilen görsel
  o şarkı için her yerde kullanılır: panel, çalma listesi, dinleme geçmişi ve bildirim kartı. Özel görseli olan
  şarkının adının yanında soluk "(özel)" yazar.
- **Bildirim için tek görsel.** Bildirim ayarlarında "İkon: Şarkının kendi görseli / Tek görsel" seçeneği.
  "Tek görsel" seçilirse bildirim kartı bütün şarkılarda aynı görseli gösterir; "Görseli seç" düğmesi aynı
  seçiciyi açar. Bu ayar şarkı başına görselleri değiştirmez, sadece bildirimde onların yerine geçer.
- **Görsel seçici ekranı** iki sekmeli:
  - "Eşyalar": oyundaki ve yüklü modlardaki bütün eşyalar, arama kutulu bir ızgarada (`BuiltInRegistries.ITEM`).
    Arama eşya kimliğinde ve oyuncunun dilindeki adında yapılır.
  - "Kendi resimlerim": `config/quietplease/icons/` klasöründeki PNG dosyaları. "Klasörü aç" ve "Yenile"
    düğmeleri. Klasör yoksa ilk açılışta oluşturulur.
  - Altta "Varsayılan" (otomatik görsele döner), "İptal" ve "Bitti".

Config:

```json
"tracks": {
  "minecraft:records/pigstep": { "icon": "item:minecraft:nether_star" },
  "minecraft:music/game/calm1": { "icon": "file:kapak1.png" }
},
"options": { "popupIconMode": "song", "popupIcon": "item:minecraft:jukebox" }
```

- `icon` sadece özel görsel seçilmişse yazılır. Eşya artık yoksa (mod kaldırıldı) ya da dosya silindiyse otomatik
  görsele dönülür, config silinmez; mod ya da dosya geri gelince görsel de geri gelir.
- Eski sürüm bu anahtarları tanımaz ve görmezden gelir, dosya bozulmaz.

Yapılacaklar:
- Yeni sınıf `music/TrackIcons`: şarkı kimliği → görsel eşlemesi, config okuma/yazma, `iconFor` yerine geçen
  `TrackIcons.of(track)`. Dönen değer ya bir `ItemStack` ya da bir doku kimliği; çizim tek bir
  `TrackIcons.draw(g, track, x, y, size)` yardımcısından yapılır. Bugün `iconFor` kullanan dört yer
  (`QuietPleaseScreen`, `QuietPlaylistScreen`, `ListenHistoryScreen`, `SongPopup`) buna geçer.
- PNG yükleme: `NativeImage.read`, kare değilse ortadan kare kırpılır, 64×64'ten büyükse küçültülür (bellek için),
  `DynamicTexture` olarak `quietplease:icons/<dosya-adı-özeti>` kimliğiyle kaydedilir. Dosya en fazla 2 MB;
  okunamayan ya da PNG olmayan dosya listede soluk ve "okunamadı" ipucuyla görünür, seçilemez. Dokular ekran
  kapanınca değil, "Yenile"de ya da kaynak yeniden yüklenince serbest bırakılır.
- Yeni ekran `gui/IconPickerScreen`: sekmeler, arama `EditBox`, kaydırılabilir ızgara (yüzlerce mod eşyası
  olabilir; sadece görünen satırlar çizilir), dosya ızgarası, alt düğmeler.
- `QuietPleaseScreen` satırında ikon alanı tıklanabilir olur (fare üstündeyken beyaz çerçeve, ipucu
  "Görseli değiştir"). Not seslerinde (`NOTE`) de çalışır.
- `SongPopupSettingsScreen`: "İkon" aç/kapa düğmesinin yanına "İkon: Şarkının kendi görseli / Tek görsel"
  ve "Görseli seç" düğmesi.
- Sürüm farkları: `DynamicTexture` kurucusu, doku kaydı ve doku çizme çağrısı sürümler arasında değişti
  (26.x `GuiGraphicsExtractor`, 1.20.1–1.21.1 `GuiGraphics`, 1.18.2–1.19.2 modun kendi sarmalayıcısı).
  Yükleme ve çizim kodu her dalda ayrı uyarlanır ve test edilir.

---

## Görünüm sekmesinin yeni düzeni

Bugün 3 satır (6 düğme). Yeni hali:

```
[ ESC menüsü düğmesi ]        [ Ayarlar düğmesi ]
[ Düğme köşesi: Sağ üst ]     [ Yazı rengi: Yeşil ]
[ Çalan şarkı yazısı ]        [ Ortam seslerini göster ]
[ Şarkı bildirimi ]           [ Bildirim ayarları... ]
[ Şarkı göstergesi ]          [ Gösterge ayarları... ]
[ Panel görünümü... ]
```

Kısa ekranlarda (`height < 270`, `compact`) 6 satır sığmalı; 1.18.2 ve 1.19.2'de 854×480 pencerede
ve GUI ölçeği 3'te test edilir. Sığmazsa sekme ikiye bölünür ("Görünüm" ve "Göstergeler").

## Çeviriler

Her yeni ayar için ad ve ipucu (`.tooltip`) anahtarları 7 dile eklenir: en_us, tr_tr, de_de, es_es, pt_br,
ru_ru, zh_cn. Tema adları da çevrilir.

## Sürümlere taşıma

| Dal | GUI API'si | Not |
|---|---|---|
| mc/26.4 | `GuiGraphicsExtractor`, `Hud` | ilk yapılan dal |
| mc/26.3, mc/26.2 | `GuiGraphicsExtractor`, `Hud` | 26.4'ten küçük farklar (fare bilgisi, `Mth.clamp`) |
| mc/26.1.2 | `GuiGraphicsExtractor`, `Gui` | HUD kancası `Gui` sınıfında |
| multiloader (1.21.1), mc/1.20.1 | `GuiGraphics`, `Gui` | |
| mc/1.19.2, mc/1.18.2 | `PoseStack` + modun kendi `gui/GuiGraphics` sarmalayıcısı | çizim kodu sarmalayıcı sayesinde büyük ölçüde aynı kalır |

Her dalda sıra: kodu taşı, derle, `runClient` ile Ayarlar > Görünüm, panel teması, kaydırıcılar ve göstergeyi
kontrol et, oyunu kapat.

## Sürüm ve yayın

1. Dört özellik `mc/26.4`'te ayrı ayrı commit edilir, Fabric ve NeoForge'da oyun içinde test edilir.
2. 7 eski dala taşınır, her dalda `mod_version=2.3.1` ve "Version 2.3.1" commit'i.
3. 22 jar oluşturulur (Fabric 8, Forge 9, NeoForge 5). 26.4 Forge jar'ı yine iki ayrı derlemedir.
4. `dist/changelog-2.3.1.md`: yeni özellikler. Eski dallar 2.2.0'dan doğrudan 2.3.1'e geçtiği için not:
   "2.3.0 sadece Minecraft 26.4 desteği ekledi; bu sürümler için başka değişiklik yok."
5. CurseForge'a 22 dosya. Modrinth'e yükleme yok.
6. CurseForge açıklaması, `docs/MOD_PAGE.md` (multiloader dalı) ve site (gh-pages): sürüm 2.3.1, dosya id'leri,
   yeni özellikler. Yeni ekran görüntüleri: panel temaları ve oyun içi gösterge.

## Açık sorular

- Tema listesi (amber, slate, forest, ocean, rose, mono) yeterli mi, eklenecek ya da çıkacak tema var mı?
- Şarkı göstergesi için ayrı bir tuş istiyor musun?
- Göstergenin varsayılan konumu sol üst olsun mu?
