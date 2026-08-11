# Ekran Görüntüleri

README'deki 📸 bölümü bu klasördeki dosyaları referans alır. Dosya adı değiştirilirse
`README.md` içindeki bağlantılar da güncellenmeli.

## Mevcut görseller ✅

| Dosya | Ne gösteriyor | Nereden alındı |
|---|---|---|
| `grafana-squad-rules.png` | Kulüp/takım/oyuncu sayaçları · SENIOR kadro doluluğu · **18/6/2 limit tablosu** (kırmızı/sarı/yeşil) · mevki ve uyruk dağılımı | Grafana → Football klasörü |
| `grafana-performance.png` | Gol/asist krallığı · kaleci performansı · takım bazlı gol-asist · disiplin · maç sonuçları · transferler | Grafana → Football klasörü |
| `kibana-logs-dashboard.png` | Zaman içinde log seviyeleri · bileşene göre dağılım · en sık hata tipleri · WARN+ERROR tablosu (`errorType`, `errorKind`, `httpStatus`, `correlationId` alanlarıyla) | Kibana → Dashboards |
| `kibana-dlq-correlation.png` | DLQ'ya düşen mesaj — `queue`, `eventType`, `errorType` ve **`correlationId`** ile birlikte | Kibana → Dashboards |
| `kibana-correlation-trace.png` | **Uçtan uca iz:** tek korelasyon kimliği `http` → `kafka` → `rabbit` bileşenlerinde arka arkaya | Kibana → Discover *(aşağıdaki tarif)* |
| `rabbitmq-queues.png` | 4 kuyruk: `player.added.queue` / `.dlq`, `player.transferred.queue` / `.dlq`, DLX-DLK özellikleriyle | http://localhost:15672 |
| `prometheus-targets.png` | 4 scrape hedefi de `UP` (uygulama · grafana · prometheus · rabbitmq) | http://localhost:9090 → Status → Target health |
| `swagger-teams.png` | API başlığı + `team-controller` uçları | http://localhost:8080/swagger-ui.html |
| `swagger-players.png` | `player-controller` (PUT, transfer, reindex, stats, history, search) + `season-controller` | aynı |
| `swagger-matches-clubs.png` | `match-controller` + `club-controller` | aynı |

> **Not:** `es1.png` / `es2.png` olarak alınan iki görsel aslında **Elasticsearch değil Kibana**
> ekranıdır (Kibana, ES'in üstündeki arayüzdür); bu yüzden `kibana-*` olarak yeniden adlandırıldı.

## Eksik / eklenebilecek 🔲

| Öneri | Neden değerli | Nasıl |
|---|---|---|
| `search-players.png` | README tam metin arama iddiasında bulunuyor ama görseli yok | Swagger'da `GET /api/players/search` → *Try it out* → `q=mus` gibi bir sorgu → cevap gövdesi |

## Korelasyon izi görüntüsü nasıl alınır

`kibana-correlation-trace.png` en değerli görsel, çünkü uçtan uca izlenebilirliği kanıtlayan tek
kanıt o — dashboard'lar bunu gösteremez. Tekrar almak gerekirse:

1. **Önce iz üret.** Adı `FAIL` olan bir oyuncu ekle (yukarıdaki curl). Bu tek istek
   `http` → outbox → `kafka` → `rabbit` → DLQ zincirinin tamamını dolaşır.
2. Cevabın **`X-Correlation-Id`** başlığındaki kimliği not et. (İstersen kendi kimliğini
   gönderebilirsin: `-H "X-Correlation-Id: demo-trace-1"` — akılda tutması kolay olur.)
3. Kibana → **Discover** → data view `app-logs-*`
4. ⚠️ **Zaman aralığını önce ayarla** — varsayılan "Last 15 minutes"tır ve eski kayıt bulunmaz.
   "Last 24 hours" yeterli.
5. Arama çubuğuna: `correlationId : "<kimlik>"`
6. Sol paneldeki *Search field names* kutusundan `component` ve `message` alanlarını bul,
   üzerlerine gelince çıkan **⊕** ile kolon olarak ekle.
7. Sol paneli daralt (alan listesi Filebeat'in kullanılmayan `azure.*` alanlarıyla dolu,
   ekranı kirletir), sonra ekran görüntüsünü al.

## İpuçları

**Önce veri olsun.** Boş dashboard'un ekran görüntüsü işe yaramaz.

**Kural ihlali paneli için** kasıtlı olarak birkaç 409 üretin:
```bash
curl -X POST http://localhost:8080/api/teams/1/players -H "Content-Type: application/json" -d '{"firstName":"Ucuncu","lastName":"Kaleci","nationality":"TR","position":"GOALKEEPER","shirtNumber":25}'
```

**DLQ görüntüsü için** adı `FAIL` olan bir oyuncu ekleyin; listener bilinçli olarak hata fırlatır
ve mesaj 3 denemeden sonra DLQ'ya düşer:
```bash
curl -X POST http://localhost:8080/api/teams/1/players -H "Content-Type: application/json" -d '{"firstName":"FAIL","lastName":"Test","nationality":"TR","position":"DEFENDER","shirtNumber":44}'
```

**RabbitMQ yönetim arayüzü:** http://localhost:15672 → `myuser` / `secret`

⚠️ Ekran görüntüsünü almadan önce mesajı **tüketmeyin**. *Get messages* kullanacaksanız ack modunu
**"Nack message requeue true"** seçin; "Automatic ack" mesajı DLQ'dan siler.

**Boyut:** Görselleri 1600 px genişliği aşmayacak şekilde kırpın.
