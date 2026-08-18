# So sánh hiệu năng & Thread Pool: WebFlux vs Web MVC khi tích hợp LLM

Khi tích hợp với các mô hình ngôn ngữ lớn (LLM), phản hồi thường có tốc độ chậm, thời gian phản hồi kéo dài (tính bằng giây hoặc phút) và dữ liệu được truyền tải liên tục dưới dạng từng token (streaming). Dưới đây là phân tích chi tiết về sự khác biệt kiến trúc xử lý giữa **Spring Web MVC (Servlet Stack)** và **Spring WebFlux (Reactive Stack)**.

---

## 1. Bảng so sánh kiến trúc & hiệu năng

| Tiêu chí                   | Spring Web MVC (Servlet Stack)                                                                                                                                       | Spring WebFlux (Reactive Stack)                                                                                                                                         |
|:---------------------------|:---------------------------------------------------------------------------------------------------------------------------------------------------------------------|:------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| **Mô hình Thread**         | **Thread-per-request**:<br>Mỗi kết nối chiếm giữ hoàn toàn 1 thread cho đến khi nhận đủ dữ liệu từ LLM và hoàn tất request.                                          | **Event Loop**:<br>Một số ít thread (thường bằng số nhân CPU) xử lý phi tuần tự hàng nghìn request thông qua callback phi chặn (non-blocking).                          |
| **Hành vi Streaming**      | Luồng dữ liệu (qua `SseEmitter`) giữ chặt (block) worker thread của Tomcat trong suốt thời gian LLM sinh chữ (10–30 giây).                                           | Trả về `Flux<String>`. Event loop ghi nhận sự kiện từ LLM, đẩy nhanh xuống kênh mạng rồi lập tức giải phóng thread.                                                     |
| **Giới hạn chịu tải**      | **Dễ bị Thread Starvation (nghẽn thread pool)**:<br>Khi vượt quá giới hạn Tomcat thread pool (mặc định 200), server sẽ từ chối hoặc xếp hàng các kết nối mới.        | **Cực cao**:<br>Khả năng mở rộng không bị giới hạn bởi số lượng thread, dễ dàng duy trì hàng ngàn stream đồng thời.                                                     |
| **Tài nguyên (RAM & CPU)** | **Tốn kém**:<br>Mỗi thread Tomcat chiếm ~1MB bộ nhớ Stack JVM. Hàng ngàn thread sẽ ngốn rất nhiều RAM và làm CPU quá tải do chuyển đổi ngữ cảnh (Context Switching). | **Tối ưu**:<br>Số lượng thread cố định cực thấp (~8–16 threads), không tốn bộ nhớ stack dư thừa, CPU hoạt động liên tục không bị block.                                 |
| **Backpressure**           | **Khó kiểm soát**:<br>Nếu client đọc chậm, dữ liệu có thể dồn ứ trong hàng đợi bộ nhớ đệm Servlet gây nguy cơ tràn RAM.                                              | **Hỗ trợ tự nhiên**:<br>Backpressure truyền tín hiệu ngược dòng từ client lên tới LLM để tự động điều chỉnh tốc độ sinh dữ liệu phù hợp với tốc độ tiêu thụ của client. |

---

## 2. Phân tích chuyên sâu

```
[Spring Web MVC]
Client Request ────► [Thread Tomcat #1] (Blocked 10-30s chờ LLM) ────► Response End
                       └── Thread bị chiếm dụng hoàn toàn ──┘

[Spring WebFlux]
Client Request ────► [Event Loop Thread] ──(Đăng ký Reactive Stream)──► Giải phóng thread ngay
                            ▲
                            └── LLM Token Event ──► Đẩy chunk xuống Network Buffer
```

- **Web MVC (Blocking I/O):** Thích hợp cho các API xử lý ngắn hạn (CRUD thông thường, database blocking JDBC). Khi đối mặt với LLM streaming có thời gian kết nối dài (Long-lived connections), pool thread nhanh chóng cạn kiệt.
- **WebFlux (Non-blocking I/O):** Kiến trúc Netty non-blocking giúp duy trì hàng chục nghìn kết nối Server-Sent Events (SSE) mở đồng thời với chi phí phần cứng tối thiểu.

---

## 3. Minh chứng chạy thực tế (Console Log)

### Lệnh gọi Endpoint (cURL)
Chạy thử nghiệm gọi endpoint SSE với tham số cấu hình động (`temp=0.8`, `maxTokens=500`):

```bash
curl.exe -v -N "http://localhost:8080/api/v1/incident/stream?rawMessage=Analyze+database+network+incident&temp=0.8&maxTokens=500"
```

### Kết quả log console nhận phản hồi SSE

```http
* Host localhost:8080 was resolved.
* IPv6: ::1
* IPv4: 127.0.0.1
*   Trying [::1]:8080...
* Established connection to localhost (::1 port 8080) from ::1 port 52639 
* using HTTP/1.x
> GET /api/v1/incident/stream?rawMessage=Analyze+database+network+incident&temp=0.8&maxTokens=500 HTTP/1.1
> Host: localhost:8080
> User-Agent: curl/8.21.0
> Accept: */*
> 
* Request completely sent off
< HTTP/1.1 200 OK
< transfer-encoding: chunked
< X-Accel-Buffering: no
< Content-Type: text/event-stream;charset=UTF-8
< X-Accel-Buffering: no
< 
data:[LOGISTICS
data: 
data:INCIDENT
data: 
data:ANALYSIS
data: 
data:REPORT]
data:
data:
data:•
data: 
data:Incident
data: 
data:Request:
data: 
data:[UserMessage{content='Analyze
data: 
data:database
data: 
data:network
data: 
data:incident',
data: 
data:properties={messageType=USER},
data: 
data:messageType=USER}]
data:
data:
data:•
data: 
data:Severity
data: 
data:Level:
data: 
data:CRITICAL
data: 
data:(Logistics
data: 
data:Delay)
data:
data:
data:•
data: 
data:Configured
data: 
data:Temperature:
data: 
data:0.8
data:
data:
data:•
data: 
data:Max
data: 
data:Tokens
data: 
data:Limit:
data: 
data:500
data:
data:
data:•
data: 
data:Analysis
data: 
data:Status:
data: 
data:Fetching
data: 
data:telemetry...
data:
data:
data:•
data: 
data:Root
data: 
data:Cause
data: 
data:identified:
data: 
data:Network
data: 
data:congestion
data: 
data:on
data: 
data:database
data: 
data:gateway
data: 
data:(DB_GW_04).
data:
data:
data:•
data: 
data:Proposed
data: 
data:Mitigation:
data: 
data:Automatically
data: 
data:rerouting
data: 
data:queue
data: 
data:traffic
data: 
data:to
data: 
data:Secondary
data: 
data:API
data: 
data:region.
data:
data:
data:•
data: 
data:System
data: 
data:Status:
data: 
data:All
data: 
data:services
data: 
data:restored
data: 
data:to
data: 
data:healthy
data: 
data:parameters.
data:
data:
data:•
data: 
data:Report
data: 
data:completed.

* Connection #0 to host localhost:8080 left intact
```