# Bài 1: Phân Tích & Lựa Chọn Phương Thức Truyền Tải (Transport) Cho MCP Server

## 1. Ma trận so sánh Stdio Transport và SSE Transport

| Tiêu chí | Stdio Transport | SSE Transport |
|---|---|---|
| **Kênh truyền thông vật lý** | Giao tiếp trực tiếp giữa MCP Client và MCP Server thông qua `stdin/stdout` của process. Không cần TCP/IP. | Giao tiếp qua HTTP/HTTPS, sử dụng kết nối HTTP lâu dài để Server gửi dữ liệu về Client. |
| **Phạm vi triển khai mạng** | Chủ yếu dùng cho local process, Client và Server thường chạy trên cùng một máy. | Phù hợp với mạng nội bộ, Cloud, Kubernetes hoặc Internet, khi Client và Server nằm trên các máy khác nhau. |
| **Độ trễ (Latency)** | Rất thấp vì dữ liệu truyền trực tiếp qua pipe của hệ điều hành, không cần xử lý TCP/HTTP. | Cao hơn Stdio do có TCP/HTTP và có thể có TLS, nhưng vẫn phù hợp với ứng dụng real-time. |
| **Mức độ phức tạp bảo mật** | Thấp. Không cần mở network endpoint, TLS hoặc authentication ở tầng network. Có thể tận dụng quyền của process/OS. | Cao hơn. Cần bảo vệ HTTP endpoint, có thể cần HTTPS/TLS, API Key, OAuth/JWT, Authorization, Firewall... |
| **Khả năng triển khai phân tán** | Thấp. Thường Client và Server chạy cùng máy. | Cao. Client và Server có thể nằm trên các máy chủ hoặc Cloud khác nhau. |
| **Tính phù hợp** | IDE tooling, local database, local filesystem, automated testing. | Microservices, Cloud, hệ thống phân tán và kết nối với Server của đối tác. |

### Nhận xét

Có thể khái quát:

- **Stdio = Local, đơn giản, nhanh, ít overhead.**
- **SSE = Network, phân tán, linh hoạt nhưng cần thêm cơ chế bảo mật.**

Vì vậy, tiêu chí quan trọng nhất khi lựa chọn Transport là **Client và MCP Server có cần giao tiếp qua mạng hay không**.

---

# 2. Lựa chọn Transport cho từng kịch bản

## Kịch bản A – Local IDE Tooling

### Lựa chọn: Stdio Transport

Trong kịch bản này, MCP Server Java và IDE Cursor/Antigravity đều chạy trên **máy tính cá nhân của lập trình viên**. MCP Server có nhiệm vụ đọc PostgreSQL local và hỗ trợ sinh SQL an toàn.

Stdio là lựa chọn tối ưu vì:

- Client và Server nằm trên cùng một máy.
- Không cần mở HTTP endpoint ra mạng.
- Không cần cấu hình IP, port hoặc firewall.
- Không cần TLS hoặc authentication ở tầng network.
- Độ trễ thấp vì giao tiếp thông qua `stdin/stdout`.
- Giảm attack surface do Server không phải expose network service.
- Có thể kiểm soát quyền truy cập PostgreSQL bằng quyền của process và tài khoản database.

Đặc biệt, bài toán này không có nhu cầu để nhiều máy hoặc nhiều Client từ xa truy cập MCP Server. Vì vậy sử dụng SSE sẽ tạo thêm hạ tầng không cần thiết.

**Kết luận: Kịch bản A → Stdio.**

---

## Kịch bản B – Cloud Multi-Tenant Microservices

### Lựa chọn: SSE Transport

Trong kịch bản này, hệ thống CSKH chạy trên Kubernetes Cloud của RikkeiExpress, trong khi MCP Server quản lý GPS Tracker nằm trên **Cloud Server của đối tác vận tải bên thứ ba**.

Hai hệ thống nằm ở các môi trường mạng khác nhau nên cần cơ chế giao tiếp qua network.

SSE phù hợp vì:

- Cho phép MCP Client kết nối tới MCP Server thông qua HTTP/HTTPS.
- Phù hợp với kiến trúc Microservices và Cloud.
- Client và Server không cần chạy cùng máy.
- Có thể triển khai MCP Server phía sau Reverse Proxy, API Gateway hoặc Load Balancer.
- Có thể sử dụng HTTPS để mã hóa dữ liệu.
- Có thể bổ sung Authentication và Authorization.
- Có thể áp dụng Firewall, IP Allowlist, VPN hoặc Private Network.

Với hệ thống Multi-Tenant, cần đặc biệt chú ý đến Authorization để đảm bảo tenant này không thể truy cập dữ liệu của tenant khác.

**Kết luận: Kịch bản B → SSE.**

---

## Kịch bản C – Local Automated Testing Suite

### Lựa chọn: Stdio Transport

Spring Boot ChatClient và MCP Server đều chạy trên **máy tính của QA Tester**, trong khi MCP Server cần đọc/ghi file trong thư mục:

```text
C:/test-reports/