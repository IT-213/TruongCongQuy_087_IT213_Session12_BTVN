# Bài 2: Dò Lỗi & Tối Ưu Cấu Hình — Xử Lý Bẫy Ô Nhiễm Standard Output (Stdio Pollution)

## 1. Phân tích nguyên nhân kỹ thuật

Khi MCP Server sử dụng **Stdio Transport**, luồng `Standard Output (System.out)` không còn đơn thuần là nơi để in thông tin console. Nó được sử dụng làm **kênh truyền dữ liệu chính giữa MCP Server và MCP Client**.

MCP Client như Claude Desktop sẽ đọc dữ liệu từ `stdout` của MCP Server và mong đợi dữ liệu nhận được tuân theo định dạng **JSON-RPC**.

Ví dụ một message hợp lệ:

```json
{"jsonrpc":"2.0","id":1,"result":{"tools":[]}}

Do đó, nếu Spring Boot hoặc Logback ghi thêm nội dung khác vào System.out, luồng dữ liệu sẽ bị "ô nhiễm".

Ví dụ khi Server khởi động:

  ____             _             _
 / ___| _ __  _ __(_)_ __   __ _| |
| |  _ | '_ \| '__| | '_ \ / _` | |
| |_| || |_) | |  | | | | | (_| | |
 \____|| .__/|_|  |_|_| |_|\__, |_|
       |_|                  |___/

hoặc:

2026-08-26 15:30:01 INFO  LogisticsMcpServerApplication : Started...

Nếu những nội dung này được ghi vào stdout, Claude Desktop sẽ đọc chúng như một phần của message MCP.

Thay vì nhận được:

{"jsonrpc":"2.0","id":1,"result":{"tools":[]}}

Client có thể nhận:

2026-08-26 15:30:01 INFO Started...
{"jsonrpc":"2.0","id":1,"result":{"tools":[]}}

JSON-RPC parser không thể phân tích chuỗi trên như một JSON hợp lệ và dẫn đến lỗi:

Failed to parse JSON-RPC message from MCP Server.
Unexpected token...
Tại sao lỗi này có thể làm tê liệt hoàn toàn Stdio?

Với Stdio Transport, có thể hình dung:

MCP Client
   |
   | stdin/stdout
   |
MCP Server

Trong đó:

stdout = Kênh dữ liệu MCP/JSON-RPC
stderr = Kênh log/debug

Vì vậy, stdout phải được coi là protocol channel chứ không phải console log thông thường.

Chỉ cần một ký tự hoặc một dòng không thuộc JSON-RPC xuất hiện trên stdout, Client có thể không parse được message. Khi đó quá trình giao tiếp MCP có thể bị ngắt và Client thông báo:

Connection terminated unexpectedly.

Do đó, đối với MCP Server sử dụng Stdio, nguyên tắc quan trọng là:

Không được ghi bất kỳ log, banner, debug message hoặc text tùy ý nào vào System.out.

2. Bản vá LogisticsMcpServerApplication.java

Cần tắt hoàn toàn Spring Boot Banner bằng Banner.Mode.OFF.

File:

src/main/java/com/rikkei/mcp/LogisticsMcpServerApplication.java

Code sau khi sửa:

package com.rikkei.mcp;

import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class LogisticsMcpServerApplication {

    public static void main(String[] args) {
        SpringApplication application =
                new SpringApplication(LogisticsMcpServerApplication.class);

        // Tắt hoàn toàn Spring Boot ASCII Banner
        application.setBannerMode(Banner.Mode.OFF);

        application.run(args);
    }
}
Giải thích

Thay vì gọi trực tiếp:

SpringApplication.run(LogisticsMcpServerApplication.class, args);

ta tạo một đối tượng SpringApplication:

SpringApplication application =
        new SpringApplication(LogisticsMcpServerApplication.class);

Sau đó cấu hình:

application.setBannerMode(Banner.Mode.OFF);

để Spring Boot không in ASCII Banner khi khởi động.

Cuối cùng:

application.run(args);

để khởi chạy ứng dụng.

3. Bản vá logback-spring.xml

Tạo file:

src/main/resources/logback-spring.xml

Nội dung:

<?xml version="1.0" encoding="UTF-8"?>

<configuration>

    <!--
        ConsoleAppender mặc định sử dụng System.out.
        Ở đây cấu hình target="SYSTEM_ERR" để toàn bộ log
        được ghi sang System.err.
    -->
    <appender name="STDERR"
              class="ch.qos.logback.core.ConsoleAppender">

        <target>System.err</target>

        <encoder>
            <pattern>
                %d{yyyy-MM-dd HH:mm:ss.SSS} %-5level [%thread] %logger{36} - %msg%n
            </pattern>
        </encoder>

    </appender>

    <!--
        Root Logger:
        DEBUG, INFO, WARN, ERROR đều được ghi vào System.err.
    -->
    <root level="DEBUG">
        <appender-ref ref="STDERR"/>
    </root>

</configuration>
Kết quả

Sau cấu hình này:

System.out
    ↓
MCP JSON-RPC

còn:

System.err
    ↓
Spring Boot / Logback logs

Ví dụ log:

2026-08-26 15:30:01.123 INFO  [main] c.r.m.LogisticsMcpServerApplication - Started application

sẽ được ghi vào:

System.err

thay vì:

System.out
4. Giải thích cơ chế System.out và System.err

Stdio của MCP sử dụng hai luồng độc lập:

                 MCP Server
                    |
          +---------+---------+
          |                   |
      System.out          System.err
          |                   |
          ↓                   ↓
   JSON-RPC messages      Application logs
          |                   |
          ↓                   ↓
      MCP Client          Developer/
      Claude Desktop      Console/IDE
System.out

System.out phải được dành cho protocol messages.

Ví dụ:

{"jsonrpc":"2.0","method":"tools/list","id":1}

Claude Desktop sẽ đọc dữ liệu từ stdout và parse theo JSON-RPC.

Nếu ghi:

DEBUG: Connecting database...

vào stdout, Client có thể coi dòng đó là dữ liệu MCP và parse thất bại.

System.err

System.err được sử dụng cho diagnostic output, tức là các thông tin log, warning hoặc error.

Ví dụ:

INFO  Starting Logistics MCP Server
DEBUG Connecting to PostgreSQL
ERROR Database connection failed

Những dữ liệu này không được coi là message JSON-RPC trên stdout.

Do đó, lập trình viên vẫn có thể theo dõi log của ứng dụng mà không làm ảnh hưởng đến protocol channel của MCP.

5. Vì sao System.err không làm hỏng JSON-RPC?

Điểm quan trọng là:

stdout ≠ stderr

Hai stream này được hệ điều hành quản lý riêng biệt.

Khi MCP Client khởi chạy Server bằng Stdio:

MCP Client
    |
    |------ stdin ------> MCP Server
    |
    |<----- stdout ------ MCP Server
    |
    |<----- stderr ------ MCP Server

Client lấy dữ liệu MCP/JSON-RPC từ stdout.

Trong khi đó, stderr có thể được sử dụng để hiển thị log cho developer hoặc được hệ thống host thu thập.

Vì vậy:

JSON-RPC → stdout
Log      → stderr

là cách phân tách đúng cho MCP Server sử dụng Stdio.

6. Tổng kết bản vá

Sau khi áp dụng hai thay đổi:

LogisticsMcpServerApplication.java
application.setBannerMode(Banner.Mode.OFF);
logback-spring.xml
<target>System.err</target>

kiến trúc sẽ trở thành:

                  MCP Server
                      |
             +--------+--------+
             |                 |
             ↓                 ↓
         System.out        System.err
             |                 |
             ↓                 ↓
        JSON-RPC           Logback
             |                 |
             ↓                 ↓
      Claude Desktop       Developer

Nhờ đó:

Spring Boot Banner không làm ô nhiễm stdout.
Log INFO không làm ô nhiễm stdout.
Log DEBUG không làm ô nhiễm stdout.
Log ERROR không làm ô nhiễm stdout.
JSON-RPC được truyền nguyên vẹn qua stdout.
Developer vẫn theo dõi được log thông qua stderr.
MCP Client có thể parse message JSON-RPC chính xác.
Kết luận

Đối với MCP Server sử dụng Stdio, stdout phải được xem là một kênh giao thức độc quyền cho JSON-RPC. Mọi log, banner hoặc thông tin debug phải được chuyển sang stderr. Việc tắt Spring Boot Banner bằng Banner.Mode.OFF và cấu hình Logback sử dụng System.err giúp loại bỏ hoàn toàn lỗi Stdio Pollution, đảm bảo MCP Client có thể giao tiếp ổn định với MCP Server.