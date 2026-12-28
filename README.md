# QUEUECARE

> **Hospital Discovery, Smart Booking & Patient Flow Management Platform**
>
> Nền tảng tìm kiếm bệnh viện, đặt lịch khám thông minh và quản lý luồng bệnh nhân, giúp kết nối người bệnh với cơ sở y tế, tối ưu quy trình tiếp nhận, khám chữa bệnh và điều phối hàng đợi.

<p align="center">
  <img src="https://img.shields.io/badge/Project-QUEUECARE-2563EB?style=for-the-badge" alt="QUEUECARE"/>
  <img src="https://img.shields.io/badge/Backend-Spring%20Boot-6DB33F?style=for-the-badge&logo=springboot&logoColor=white" alt="Spring Boot"/>
  <img src="https://img.shields.io/badge/Frontend-Next.js-000000?style=for-the-badge&logo=next.js&logoColor=white" alt="Next.js"/>
  <img src="https://img.shields.io/badge/Database-PostgreSQL-4169E1?style=for-the-badge&logo=postgresql&logoColor=white" alt="PostgreSQL"/>
  <img src="https://img.shields.io/badge/Language-TypeScript-3178C6?style=for-the-badge&logo=typescript&logoColor=white" alt="TypeScript"/>
</p>

---

## Mục lục

- [1. Giới thiệu](#1-giới-thiệu)
- [2. Tính năng chính](#2-tính-năng-chính)
- [3. Phạm vi MVP](#3-phạm-vi-mvp)
- [4. Kiến trúc hệ thống](#4-kiến-trúc-hệ-thống)
- [5. Tech Stack](#5-tech-stack)
- [6. Cấu trúc Repository](#6-cấu-trúc-repository)
- [7. Bắt đầu nhanh](#7-bắt-đầu-nhanh)
- [8. Quy ước phát triển](#8-quy-ước-phát-triển)
- [9. Kiểm thử](#9-kiểm-thử)
- [10. Bảo mật và quyền riêng tư](#10-bảo-mật-và-quyền-riêng-tư)
- [11. Lộ trình phát triển](#11-lộ-trình-phát-triển)
- [12. Rủi ro và các vấn đề cần xác nhận](#12-rủi-ro-và-các-vấn-đề-cần-xác-nhận)
- [13. Tài liệu dự án](#13-tài-liệu-dự-án)
- [14. Đóng góp](#14-đóng-góp)
- [15. Đội ngũ phát triển](#15-đội-ngũ-phát-triển)
- [16. Giấy phép](#16-giấy-phép)

---

## 1. Giới thiệu

### 1.1. Tổng quan dự án

**QUEUECARE** là nền tảng quản lý quy trình khám chữa bệnh thông minh, hỗ trợ người bệnh tìm kiếm bệnh viện, tra cứu dịch vụ y tế, xem lịch khám còn trống, đặt lịch hẹn và theo dõi toàn bộ quá trình khám chữa bệnh.

Hệ thống không chỉ tập trung vào việc đặt lịch khám mà còn giải quyết bài toán quản lý và điều phối luồng bệnh nhân tại bệnh viện.

> **Trạng thái Backend (2026-12-19):** README mô tả tầm nhìn sản phẩm; không phải mọi tính năng trong hành trình bên dưới đã được triển khai. Backend hiện có 45 route mappings trong 9 REST controllers, gồm Authentication/RBAC, Organization/Facility/Department CRUD và 8 public Discovery GET routes, patient self-service, Administrative Patients và Administrative Users. Booking, scheduling, queue, payment, notification và clinical workflows chưa được triển khai. Xem các [tài liệu API hiện có](#13-tài-liệu-dự-án) để biết phạm vi và trạng thái xác minh.

Thay vì để tất cả bệnh nhân tập trung tại khu vực tiếp nhận hoặc trước phòng khám, QUEUECARE hỗ trợ phân phối bệnh nhân đến các khu vực chờ phù hợp, quản lý thứ tự phục vụ và thông báo khi bệnh nhân gần đến lượt.

Đặc biệt, hệ thống hỗ trợ cả hai hình thức tiếp nhận:

- **Appointment Booking:** Bệnh nhân đặt lịch khám trước thông qua hệ thống.
- **Walk-in Registration:** Bệnh nhân đến trực tiếp bệnh viện và được nhân viên tiếp nhận tạo lượt khám.

### 1.2. Vấn đề thực tế

Các vấn đề mà QUEUECARE hướng đến giải quyết:

1. Người bệnh mất nhiều thời gian tìm kiếm bệnh viện, bác sĩ và dịch vụ phù hợp.
2. Khó nắm bắt lịch khám và số lượng chỗ còn trống.
3. Tình trạng tập trung đông bệnh nhân tại khu vực tiếp nhận và phòng khám.
4. Khó kiểm soát thứ tự và tiến độ phục vụ bệnh nhân.
5. Thiếu thông tin cập nhật khi bệnh nhân cần thực hiện thêm xét nghiệm hoặc quay lại bác sĩ.
6. Nhân viên y tế gặp khó khăn trong việc điều phối bệnh nhân giữa các khoa, phòng và khu vực chờ.

### 1.3. Mục tiêu hệ thống

| Mã     | Mục tiêu             | Mô tả                                                            |
| ------ | -------------------- | ---------------------------------------------------------------- |
| OBJ-01 | Hospital Discovery   | Tìm kiếm bệnh viện, cơ sở y tế, khoa và dịch vụ.                 |
| OBJ-02 | Schedule Management  | Quản lý lịch khám và công suất tiếp nhận.                        |
| OBJ-03 | Smart Booking        | Đặt, xem, thay đổi và hủy lịch khám.                             |
| OBJ-04 | Payment Management   | Hỗ trợ đặt cọc và thanh toán.                                    |
| OBJ-05 | Check-in             | Xác nhận bệnh nhân đến cơ sở y tế.                               |
| OBJ-06 | Queue Management     | Quản lý hàng đợi và điều phối bệnh nhân.                         |
| OBJ-07 | Encounter Management | Theo dõi quy trình khám, xét nghiệm và tái khám trong cùng lượt. |
| OBJ-08 | Administration       | Quản lý tài khoản, tổ chức, cơ sở và phân quyền.                 |
| OBJ-09 | Security             | Bảo vệ dữ liệu và kiểm soát truy cập.                            |

### 1.4. Hành trình bệnh nhân

```text
Hospital Discovery
       |
       v
Select Hospital & Department
       |
       v
Select Doctor / Medical Service
       |
       v
Check Available Schedule
       |
       v
Appointment Booking
       |
       v
Deposit / Payment (if required)
       |
       v
Hospital Check-in
       |
       v
Encounter Creation
       |
       v
Queue Ticket Generation
       |
       v
Waiting Area Assignment
       |
       v
Doctor Consultation
       |
       +----------------------+
       |                      |
       v                      v
  Consultation          Service Order
                              |
                              v
                         Service Task
                              |
                              v
                         Diagnostics
                              |
                              v
                         Result Verification
                              |
                              v
                       Return to Doctor
                              |
                              v
                       Encounter Complete
```

### 1.5. Đối tượng sử dụng

| Vai trò        | Trách nhiệm                                              |
| -------------- | -------------------------------------------------------- |
| Guest          | Tìm kiếm và xem thông tin bệnh viện, khoa, dịch vụ.      |
| User / Patient | Quản lý hồ sơ, đặt lịch, check-in và theo dõi lượt khám. |
| Admin          | Quản lý hệ thống và dữ liệu trong phạm vi được cấp.      |
| Doctor         | Quản lý quá trình khám và chỉ định dịch vụ.              |
| Receptionist   | Tiếp nhận bệnh nhân, check-in và hỗ trợ đặt lịch.        |
| Queue Staff    | Gọi lượt, chuyển hàng đợi và điều phối bệnh nhân.        |
| Medical Staff  | Thực hiện dịch vụ, xét nghiệm và cập nhật kết quả.       |
| System         | Xử lý nghiệp vụ, trạng thái, thông báo và audit log.     |

**Lưu ý:** Trong giai đoạn Identity & RBAC ban đầu, hai business role chính là `ROLE_USER` và `ROLE_ADMIN`. Các vai trò nghiệp vụ như Doctor, Receptionist, Queue Staff và Medical Staff sẽ được mở rộng theo từng module. Không mặc định các quyền này đã được triển khai.

---

## 2. Tính năng chính

QUEUECARE được chia thành các module nghiệp vụ độc lập về mặt chức năng, nhưng hoạt động trong một hệ thống thống nhất theo kiến trúc Modular Monolith.

### 2.1. Authentication & Identity Management

- Đăng ký tài khoản.
- Đăng nhập và đăng xuất.
- Xác thực bằng JWT.
- Refresh Token.
- Đổi mật khẩu.
- Quản lý thông tin tài khoản.
- Quản lý trạng thái tài khoản.
- Phân quyền USER và ADMIN.

### 2.2. Patient Profile Management

- Tạo hồ sơ bệnh nhân.
- Liên kết tài khoản người dùng với hồ sơ bệnh nhân.
- Xem và cập nhật thông tin cá nhân.
- Quản lý thông tin liên hệ.
- Tìm kiếm hồ sơ bệnh nhân theo quyền.
- Kiểm soát quyền sở hữu hồ sơ.

Nguyên tắc thiết kế: `User` là tài khoản đăng nhập, trong khi `Patient` là hồ sơ người bệnh. Hai thực thể này không được đồng nhất.

### 2.3. Hospital Discovery

- Xem danh sách tổ chức y tế.
- Tìm kiếm bệnh viện theo tên và địa điểm.
- Xem thông tin cơ sở y tế.
- Xem danh sách khoa và phòng khám.
- Xem danh sách bác sĩ.
- Tìm kiếm dịch vụ khám chữa bệnh.
- Xem thông tin và giá dịch vụ.

### 2.4. Doctor & Medical Service Management

- Quản lý thông tin bác sĩ.
- Liên kết bác sĩ với khoa và cơ sở y tế.
- Quản lý chuyên khoa.
- Quản lý danh mục dịch vụ.
- Cấu hình giá dịch vụ.
- Cấu hình thời lượng khám dự kiến.
- Quản lý lịch làm việc bác sĩ.
- Cấu hình năng lực tiếp nhận bệnh nhân.

### 2.5. Appointment & Booking Management

- Xem lịch khám còn trống.
- Kiểm tra số lượng chỗ còn lại.
- Đặt lịch khám.
- Xác nhận lịch hẹn.
- Xem lịch sử đặt lịch.
- Thay đổi lịch hẹn.
- Hủy lịch theo chính sách.
- Quản lý tiền đặt cọc.
- Xử lý hoàn tiền.
- Xử lý trường hợp bệnh nhân không đến khám.

### 2.6. Payment Management

- Tạo giao dịch thanh toán.
- Quản lý tiền đặt cọc.
- Theo dõi trạng thái thanh toán.
- Xác nhận thanh toán.
- Xử lý callback/webhook.
- Chống xử lý giao dịch trùng lặp.
- Hỗ trợ hoàn tiền theo chính sách.

Cổng thanh toán bên ngoài được tích hợp thông qua adapter để tránh phụ thuộc trực tiếp vào một nhà cung cấp.

### 2.7. Check-in & Encounter Management

- Check-in bệnh nhân có lịch hẹn.
- Tiếp nhận bệnh nhân Walk-in.
- Xác nhận thông tin bệnh nhân.
- Ghi nhận thời gian đến.
- Tạo Encounter cho lượt khám thực tế.
- Theo dõi trạng thái tiếp nhận.
- Xử lý bệnh nhân đến sớm hoặc đến muộn.
- Hoàn tất lượt khám.

### 2.8. Queue Management

Đây là một trong những module nghiệp vụ cốt lõi của QUEUECARE.

Các chức năng:

- Tạo Queue Ticket.
- Cấp số thứ tự.
- Phân phối bệnh nhân đến khu vực chờ.
- Quản lý Queue Station.
- Quản lý Waiting Area.
- Gọi bệnh nhân.
- Gọi trước lượt (Pre-call).
- Bỏ qua lượt.
- Chuyển hàng đợi.
- Xử lý No-show.
- Theo dõi tiến độ phục vụ.
- Cập nhật trạng thái theo thời gian thực khi triển khai WebSocket.

Các trạng thái Queue Ticket dự kiến:

| Trạng thái    | Ý nghĩa              |
| ------------- | -------------------- |
| `WAITING`     | Đang chờ             |
| `ASSIGNED`    | Đã được phân khu vực |
| `PRE_CALL`    | Chuẩn bị được gọi    |
| `CALLED`      | Đã được gọi          |
| `IN_SERVICE`  | Đang được phục vụ    |
| `COMPLETED`   | Hoàn thành           |
| `SKIPPED`     | Bỏ qua lượt          |
| `CANCELLED`   | Đã hủy               |
| `NO_SHOW`     | Không có mặt         |
| `TRANSFERRED` | Đã chuyển hàng đợi   |
| `PAUSED`      | Tạm dừng             |

### 2.9. Consultation & Diagnostics

Hệ thống hỗ trợ quản lý quá trình khám và các dịch vụ phát sinh trong một Encounter.

**Service Order:**

- Bác sĩ tạo yêu cầu dịch vụ.
- Ghi nhận loại dịch vụ được chỉ định.
- Theo dõi trạng thái yêu cầu.
- Liên kết với Encounter.

**Service Task:**

- Tạo các công việc cụ thể từ Service Order.
- Theo dõi từng bước thực hiện.
- Điều phối bệnh nhân đến khu vực dịch vụ.
- Cập nhật tiến độ xử lý.

**Diagnostics:**

- Ghi nhận quá trình lấy mẫu.
- Theo dõi quá trình xử lý.
- Cập nhật kết quả.
- Xác minh kết quả theo quy trình chuyên môn.
- Điều phối bệnh nhân quay lại bác sĩ.

Các trạng thái Diagnostics dự kiến:

`ORDERED`, `WAITING_COLLECTION`, `COLLECTED`, `PROCESSING`, `RESULT_READY`, `VERIFIED`, `REVIEW_PENDING`, `REVIEWED`.

### 2.10. Notification & Dashboard

- Thông báo xác nhận lịch hẹn.
- Thông báo thay đổi lịch.
- Thông báo check-in.
- Thông báo gọi lượt.
- Thông báo chuyển khu vực chờ.
- Theo dõi trạng thái hàng đợi.
- Dashboard tổng quan bệnh viện.
- Thống kê số lượng bệnh nhân.
- Thống kê lịch hẹn.
- Theo dõi công suất tiếp nhận.
- Theo dõi hiệu suất phục vụ.

### 2.11. Administration & Audit

- Quản lý Organization.
- Quản lý Facility.
- Quản lý Department.
- Quản lý User.
- Quản lý Role và quyền truy cập.
- Quản lý phạm vi quản trị.
- Theo dõi Audit Log.
- Báo cáo hoạt động hệ thống.

---

## 3. Phạm vi MVP

QUEUECARE được định hướng phát triển theo từng giai đoạn nhằm đảm bảo hoàn thành các nghiệp vụ cốt lõi trước khi mở rộng.

### 3.1. Phạm vi triển khai

| Module             | Phạm vi MVP                                         |
| ------------------ | --------------------------------------------------- |
| Authentication     | Đăng ký, đăng nhập, JWT, Refresh Token.             |
| Identity & RBAC    | USER, ADMIN và quản lý phạm vi quyền.               |
| Patient Profile    | Quản lý hồ sơ bệnh nhân.                            |
| Hospital Discovery | Tìm kiếm bệnh viện và cơ sở y tế.                   |
| Department         | Quản lý khoa/phòng.                                 |
| Doctor             | Quản lý bác sĩ và lịch làm việc.                    |
| Medical Service    | Quản lý danh mục và giá dịch vụ.                    |
| Appointment        | Quản lý lịch khám.                                  |
| Booking            | Đặt, đổi và hủy lịch.                               |
| Payment            | Quản lý đặt cọc và giao dịch ở phạm vi đã tích hợp. |
| Check-in           | Xác nhận bệnh nhân đến khám.                        |
| Encounter          | Quản lý lượt khám thực tế.                          |
| Queue Management   | Cấp số và điều phối hàng đợi.                       |
| Consultation       | Quản lý quy trình khám.                             |
| Diagnostics        | Quản lý yêu cầu và trạng thái xét nghiệm.           |
| Notification       | Thông báo lịch hẹn và trạng thái lượt khám.         |
| Administration     | Quản trị hệ thống.                                  |
| Audit & Reporting  | Ghi nhận lịch sử và báo cáo cơ bản.                 |

### 3.2. Những nội dung chưa thuộc MVP

| Hạng mục                 | Phạm vi xử lý                                       |
| ------------------------ | --------------------------------------------------- |
| AI Diagnosis             | Không triển khai chẩn đoán tự động.                 |
| Emergency Classification | Không tự động phân loại cấp cứu.                    |
| Full EMR                 | Không thay thế hệ thống bệnh án điện tử chuyên sâu. |
| HIS/LIS/EMR Integration  | Chưa kết nối trực tiếp với mọi hệ thống bên ngoài.  |
| Medical Device Control   | Không điều khiển thiết bị y tế.                     |
| Advanced Insurance       | Chưa triển khai quyết toán bảo hiểm chuyên sâu.     |

### 3.3. Nguyên tắc triển khai MVP

1. Ưu tiên hoàn thành các nghiệp vụ có thể kiểm thử độc lập.
2. Ưu tiên tính chính xác của dữ liệu và trạng thái.
3. Đảm bảo kiểm tra phân quyền ở Backend.
4. Đảm bảo không vượt công suất khi đặt lịch đồng thời.
5. Phân biệt rõ lịch hẹn, lượt khám và phiếu hàng đợi.
6. Không đánh đổi bảo mật để rút ngắn tiến độ.

---

## 4. Kiến trúc hệ thống

### 4.1. Kiến trúc tổng thể

QUEUECARE sử dụng kiến trúc **Modular Monolith**.

Backend được xây dựng bằng Java 17 và Spring Boot. Các module nghiệp vụ được tổ chức riêng biệt trong cùng một ứng dụng Backend, sử dụng chung PostgreSQL và giao tiếp thông qua các lớp nghiệp vụ được kiểm soát.

Frontend sử dụng Next.js và TypeScript, giao tiếp với Backend thông qua RESTful API.

```mermaid
flowchart TB
    PATIENT["Patient / Guest"]
    STAFF["Hospital Staff"]
    ADMIN["System Admin"]

    FE["Next.js + TypeScript"]

    subgraph BACKEND["Spring Boot - Modular Monolith"]
        API["REST API Layer"]
        SECURITY["Spring Security + JWT"]

        subgraph MODULES["Business Modules"]
            AUTH["Identity & RBAC"]
            PAT["Patient Profile"]
            HOSP["Hospital Discovery"]
            DOC["Doctor & Department"]
            SERVICE["Medical Service"]
            BOOK["Appointment & Booking"]
            PAY["Payment"]
            CHECK["Check-in & Encounter"]
            QUEUE["Queue Management"]
            DIAG["Consultation & Diagnostics"]
            NOTI["Notification"]
            AUDIT["Administration & Audit"]
        end
    end

    DB[("PostgreSQL")]

    PAYMENT["Payment Gateway"]
    EMAIL["Email / SMS"]
    REALTIME["WebSocket / Realtime"]

    PATIENT --> FE
    STAFF --> FE
    ADMIN --> FE

    FE --> API
    API --> SECURITY
    SECURITY --> MODULES

    MODULES --> DB

    PAY -.-> PAYMENT
    NOTI -.-> EMAIL
    QUEUE -.-> REALTIME
```

### 4.2. Phân lớp Backend

Backend áp dụng cấu trúc phân tầng:

| Layer         | Trách nhiệm                             |
| ------------- | --------------------------------------- |
| Controller    | Tiếp nhận HTTP Request và trả Response. |
| Service       | Xử lý nghiệp vụ.                        |
| Repository    | Truy xuất dữ liệu.                      |
| Entity        | Ánh xạ thực thể cơ sở dữ liệu.          |
| DTO           | Định nghĩa dữ liệu đầu vào và đầu ra.   |
| Mapper        | Chuyển đổi Entity và DTO.               |
| Security      | Xác thực và phân quyền.                 |
| Exception     | Xử lý lỗi tập trung.                    |
| Configuration | Cấu hình ứng dụng.                      |

### 4.3. Nguyên tắc Modular Monolith

- Module được phân chia theo nghiệp vụ.
- Hạn chế phụ thuộc trực tiếp giữa các module.
- Không để Controller xử lý nghiệp vụ.
- Không truy cập Repository của module khác một cách tùy tiện.
- Các giao tiếp liên module cần thông qua service hoặc interface phù hợp.
- Các nghiệp vụ quan trọng sử dụng transaction.
- Có thể tách thành Microservices trong tương lai khi thực sự cần thiết.

### 4.4. Các quyết định kiến trúc quan trọng

| Mã      | Quyết định                                                                |
| ------- | ------------------------------------------------------------------------- |
| ADR-001 | Sử dụng Modular Monolith cho Backend.                                     |
| ADR-002 | Backend sử dụng Java 17 và Spring Boot.                                   |
| ADR-003 | Frontend sử dụng Next.js và TypeScript.                                   |
| ADR-004 | PostgreSQL là cơ sở dữ liệu chính.                                        |
| ADR-005 | Sử dụng Spring Security và JWT.                                           |
| ADR-006 | Mật khẩu được băm bằng BCrypt.                                            |
| ADR-007 | Phân quyền theo Role và phạm vi quản trị.                                 |
| ADR-008 | Phân biệt User, Patient, Appointment, Booking, Encounter và Queue Ticket. |
| ADR-009 | Một Encounter có thể phát sinh nhiều Service Order và Service Task.       |
| ADR-010 | Các thao tác quan trọng phải được ghi Audit Log.                          |

---

## 5. Tech Stack

### 5.1. Công nghệ sử dụng

| Layer              | Technology                       |
| ------------------ | -------------------------------- |
| Backend Language   | Java 17                          |
| Backend Framework  | Spring Boot                      |
| Build Tool         | Gradle                           |
| Backend Security   | Spring Security                  |
| Authentication     | JWT Access Token / Refresh Token |
| Password Hashing   | BCrypt                           |
| ORM                | Spring Data JPA / Hibernate      |
| Database           | PostgreSQL                       |
| Frontend Framework | Next.js                          |
| Frontend Language  | TypeScript                       |
| API Architecture   | RESTful API                      |
| API Testing        | Postman                          |
| Version Control    | Git / GitHub                     |

### 5.2. Công nghệ và công cụ mở rộng

Các công nghệ dưới đây có thể được lựa chọn trong quá trình triển khai khi phù hợp với nhu cầu thực tế:

| Technology        | Purpose                                             |
| ----------------- | --------------------------------------------------- |
| Docker            | Đóng gói ứng dụng.                                  |
| Docker Compose    | Khởi chạy môi trường phát triển.                    |
| WebSocket         | Cập nhật hàng đợi theo thời gian thực.              |
| Swagger / OpenAPI | Tài liệu hóa REST API.                              |
| JUnit 5           | Unit Testing.                                       |
| Mockito           | Mock dependency trong kiểm thử.                     |
| Testcontainers    | Integration Testing với môi trường thật.            |
| GitHub Actions    | CI/CD.                                              |
| Redis             | Cache hoặc hỗ trợ quản lý dữ liệu tạm thời khi cần. |

**Lưu ý:** Các công nghệ mở rộng không được xem là thành phần đã triển khai mặc định.

---

## 6. Cấu trúc Repository

Cấu trúc dưới đây là cấu trúc repository đề xuất để thống nhất quá trình phát triển. Có thể điều chỉnh tên thư mục theo cấu trúc mã nguồn thực tế.

```text
QUEUECARE/
│
├── backend/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/
│   │   │   │   └── com/queuecare/
│   │   │   │       ├── config/
│   │   │   │       ├── common/
│   │   │   │       ├── security/
│   │   │   │       │
│   │   │   │       ├── identity/
│   │   │   │       ├── patient/
│   │   │   │       ├── hospital/
│   │   │   │       ├── department/
│   │   │   │       ├── doctor/
│   │   │   │       ├── medicalservice/
│   │   │   │       ├── appointment/
│   │   │   │       ├── booking/
│   │   │   │       ├── payment/
│   │   │   │       ├── checkin/
│   │   │   │       ├── encounter/
│   │   │   │       ├── queue/
│   │   │   │       ├── consultation/
│   │   │   │       ├── diagnostics/
│   │   │   │       ├── notification/
│   │   │   │       ├── administration/
│   │   │   │       └── audit/
│   │   │   │
│   │   │   └── resources/
│   │   │       ├── application.yml
│   │   │       └── db/
│   │   │           └── migration/
│   │   │
│   │   └── test/
│   │
│   ├── build.gradle
│   ├── settings.gradle
│   └── gradlew
│
├── frontend/
│   ├── src/
│   │   ├── app/
│   │   ├── components/
│   │   ├── features/
│   │   ├── hooks/
│   │   ├── lib/
│   │   ├── services/
│   │   ├── types/
│   │   └── utils/
│   │
│   ├── public/
│   ├── package.json
│   └── tsconfig.json
│
├── docs/
│   ├── SRS.md
│   ├── ERD.md
│   ├── architecture.md
│   ├── api-documentation.md
│   ├── database-design.md
│   ├── business-rules.md
│   ├── conventions.md
│   └── adr/
│
├── postman/
│   ├── collections/
│   └── environments/
│
├── infra/
│   ├── docker/
│   └── docker-compose.yml
│
├── .gitignore
├── .env.example
└── README.md
```

### 6.1. Nguyên tắc tổ chức module

Mỗi module nghiệp vụ nên có cấu trúc riêng:

```text
patient/
├── controller/
├── service/
│   └── impl/
├── repository/
├── entity/
├── dto/
│   ├── request/
│   └── response/
├── mapper/
├── enums/
└── exception/
```

Không bắt buộc mọi module phải có đầy đủ các thư mục trên nếu nghiệp vụ chưa cần đến.

---

## 7. Bắt đầu nhanh

### 7.1. Yêu cầu môi trường

Trước khi chạy dự án, cần cài đặt:

| Công cụ    | Yêu cầu                                                 |
| ---------- | ------------------------------------------------------- |
| Git        | Phiên bản ổn định                                       |
| JDK        | Java 17                                                 |
| Gradle     | Gradle Wrapper của dự án                                |
| Node.js    | Phiên bản LTS tương thích với Next.js                   |
| npm        | Đi kèm Node.js hoặc package manager được dự án lựa chọn |
| PostgreSQL | Phiên bản tương thích với dự án                         |
| Postman    | Kiểm thử REST API                                       |
| IDE        | IntelliJ IDEA / VS Code                                 |

### 7.2. Clone repository

```bash
git clone <YOUR_REPOSITORY_URL>
cd QUEUECARE
```

### 7.3. Cấu hình Backend

#### Cấu hình PostgreSQL và environment variables

Mở Git Bash tại thư mục repository (thư mục chứa `gradlew`). Spring Boot đọc environment của process; nó **không tự động nạp** file `.env`.

| Environment variable | Bắt buộc? | Giá trị mặc định / cách sử dụng |
|---|---|---|
| `SPRING_DATASOURCE_URL` | Không, nếu dùng URL mặc định | Spring Boot override cho `spring.datasource.url`; mặc định khai báo trong `application.properties` là `jdbc:postgresql://localhost:5432/queuecare`. |
| `QUEUECARE_DB_USERNAME` | Không theo cấu hình hiện tại | Mặc định là `postgres`. Hãy cấu hình role riêng cho ứng dụng; không nên dùng PostgreSQL superuser. |
| `QUEUECARE_DB_PASSWORD` | Không theo cấu hình hiện tại | Mặc định rỗng. Cần đặt giá trị đúng cho database local; không dùng mặc định này trong môi trường triển khai. |
| `QUEUECARE_JWT_SECRET` | **Có, mọi profile** | Không có mặc định; cần ít nhất 32 ký tự. Không đưa secret vào source, collection hoặc log. |
| `QUEUECARE_JWT_ISSUER` | **Có trong profile `prod`** | Không có giá trị mặc định trong `application-prod.properties`; ở profile thường mặc định rỗng. |
| `QUEUECARE_JWT_AUDIENCE` | **Có trong profile `prod`** | Không có giá trị mặc định trong `application-prod.properties`; ở profile thường mặc định rỗng. |
| `QUEUECARE_ACCESS_TOKEN_MINUTES` | Không | Mặc định `15` phút. |
| `QUEUECARE_REFRESH_TOKEN_DAYS` | Không | Mặc định `7` ngày. |
| `QUEUECARE_BOOTSTRAP_SYSTEM_ADMIN_EMAIL` | Không | Mặc định rỗng; nếu email hoặc password bootstrap để trống thì không tạo bootstrap admin. |
| `QUEUECARE_BOOTSTRAP_SYSTEM_ADMIN_PASSWORD` | Không | Mặc định rỗng; khi dùng phải dài ít nhất 10 ký tự. Chỉ tạo tài khoản nếu email đó chưa tồn tại. |

`SPRING_DATASOURCE_URL` là tên environment property override chuẩn của Spring Boot, không phải placeholder riêng trong `application.properties`. Riêng PostgreSQL integration test còn dùng `DB_URL` làm **điều kiện bật test**, nhưng `DB_URL` không cấu hình URL datasource.

Tạo file local từ mẫu chỉ khi chưa có `.env` (không ghi đè cấu hình local hiện tại), rồi thay placeholder bằng cấu hình riêng:

```bash
test -f .env || cp .env.example .env
```

`.env.example` hiện không khai báo `SPRING_DATASOURCE_URL`; nếu cần URL khác mặc định, thêm biến đó vào `.env` local. Nạp `.env` trong Git Bash cho process hiện tại và khởi động bằng Gradle Wrapper:

```bash
set -a
source .env
set +a
./gradlew.bat bootRun
```

Các giá trị trong `.env` phải là cú pháp shell-compatible; đặt trong dấu nháy nếu có ký tự đặc biệt. `.env` và `.env.*` bị `.gitignore` loại trừ, còn `.env.example` được cho phép track. Không dùng placeholder mẫu làm credential thật.

Trong profile `prod`, issuer và audience bắt buộc. Đối với database, cấu hình username/password explicit cho role ứng dụng; fallback hiện tại (`postgres` và password rỗng) chỉ phản ánh cấu hình mặc định trong source, không phải cấu hình production khuyến nghị.

#### Schema trước khi triển khai session revocation

Session revocation hiện dùng cột `accounts.session_version`. Schema PostgreSQL phải được cập nhật để có cột này **trước khi triển khai phiên bản backend mới**; nếu thiếu, thao tác phát hành hoặc kiểm tra session có thể lỗi. Không dựa vào việc ứng dụng tự cập nhật schema ở production. Thay đổi schema cần được thực hiện và xác minh riêng theo quy trình database được phê duyệt; hướng dẫn này không chạy migration hay thay đổi database.

#### Doctor management schema

Doctor management adds the PostgreSQL DDL in [`src/main/resources/db/manual/V20261229_01__doctor_management.sql`](src/main/resources/db/manual/V20261229_01__doctor_management.sql). This project does not currently include Flyway or Liquibase, so the versioned SQL is a manual migration artifact and is **not applied automatically** by the application. Review and apply it through the approved database change process before deploying Doctor APIs; do not rely on `ddl-auto=update` to create the partial unique index that prevents duplicate active Doctor-Facility-Department assignments.

#### Chạy PostgreSQL integration test

`PostgreSqlPersistenceIntegrationTest` chỉ được kích hoạt khi environment variable `DB_URL` khớp `jdbc:postgresql:.+` (xem `@EnabledIfEnvironmentVariable`). Test cần thêm `SPRING_DATASOURCE_URL` trỏ tới database test và `QUEUECARE_DB_USERNAME` / `QUEUECARE_DB_PASSWORD` có quyền kết nối. `DB_URL` chỉ là gate; nếu chỉ đặt `DB_URL`, datasource vẫn lấy URL mặc định hoặc override `SPRING_DATASOURCE_URL`. Test không tự chạy với PostgreSQL trong `./gradlew.bat test` nếu điều kiện trên không thỏa. Dependency PostgreSQL là runtime dependency; H2 được khai báo cho test. Build hiện không khai báo Testcontainers.

Ví dụ trong Git Bash, trước khi chạy test trên database PostgreSQL **dành riêng cho test**:

```bash
export DB_URL="jdbc:postgresql://localhost:5432/queuecare_test"
export SPRING_DATASOURCE_URL="$DB_URL"
# Export QUEUECARE_DB_USERNAME and QUEUECARE_DB_PASSWORD from a secure local source.
./gradlew.bat test --tests org.example.queuecarebackend.integration.PostgreSqlPersistenceIntegrationTest
```

Chỉ chạy test này trên database PostgreSQL riêng dành cho test; test hiện dùng `@Transactional` rollback dữ liệu của test. Không trỏ tới database production hoặc database có dữ liệu cần bảo toàn.

#### Build và test

```bash
./gradlew.bat test
./gradlew.bat build
```

Các lệnh trên dùng Git Bash trên Windows. Unit/integration tests dùng H2 không yêu cầu PostgreSQL. PostgreSQL integration test chỉ chạy theo điều kiện `DB_URL` nêu trên.

#### Postman collections

Các collection hiện có:

- `postman/QUEUECARE-Foundation-MasterData.postman_collection.json` — health, readiness và CRUD Organization/Facility/Department; dùng cùng `postman/QUEUECARE-Local.postman_environment.json`.
- `postman/QUEUECARE-Identity-RBAC.postman_collection.json` — login/registration, USER và các scope admin, kiểm tra IDOR, refresh rotation và logout. Cần tự cấu hình các test account/fixture trong Postman environment; collection mô tả việc dùng dữ liệu synthetic.
- `postman/QUEUECARE-Patient-Profile.postman_collection.json` — patient profile, ownership/IDOR, admin scope và validation; dùng dữ liệu synthetic và variables được collection yêu cầu.

Không lưu credential thật, JWT, refresh token hoặc dữ liệu bệnh nhân thật trong collection/environment được commit.

### 7.4. Cấu hình Frontend

Mở terminal mới:

```bash
cd frontend
```

Cài đặt dependencies:

```bash
npm install
```

Tạo file môi trường:

```bash
cp .env.example .env.local
```

Ví dụ cấu hình:

```env
NEXT_PUBLIC_API_URL=http://localhost:8080/api/v1
```

Khởi chạy Frontend:

```bash
npm run dev
```

Truy cập:

```text
http://localhost:3000
```

### 7.5. Các địa chỉ truy cập dự kiến

| Thành phần  | URL                                                                                        |
| ----------- | ------------------------------------------------------------------------------------------ |
| Frontend    | [http://localhost:3000](http://localhost:3000)                                             |
| Backend API | [http://localhost:8080](http://localhost:8080)                                             |
| Swagger UI  | Đường dẫn entry được cấu hình là `/swagger-ui.html`; trạng thái runtime chưa được xác minh trong lần cập nhật tài liệu này. |
| PostgreSQL  | localhost:5432                                                                             |

Các URL và cổng trên là cấu hình phát triển đề xuất, cần đối chiếu với cấu hình thực tế của dự án.

### 7.6. Quy trình khởi chạy tổng quát

```text
1. Start PostgreSQL
        |
        v
2. Configure Backend Environment
        |
        v
3. Start Spring Boot Backend
        |
        v
4. Install Frontend Dependencies
        |
        v
5. Configure Frontend Environment
        |
        v
6. Start Next.js
        |
        v
7. Access QUEUECARE
```

---

## 8. Quy ước phát triển

### 8.1. Quy ước Backend

| Thành phần  | Quy ước                                                 |
| ----------- | ------------------------------------------------------- |
| Controller  | Chỉ tiếp nhận Request và trả Response.                  |
| Service     | Chứa nghiệp vụ chính.                                   |
| Repository  | Làm việc với Database.                                  |
| Entity      | Sử dụng PascalCase.                                     |
| DTO         | Tách Request và Response.                               |
| Method      | Sử dụng camelCase.                                      |
| Constant    | Sử dụng UPPER_SNAKE_CASE.                               |
| Exception   | Xử lý lỗi tập trung.                                    |
| Transaction | Sử dụng `@Transactional` khi cần đảm bảo tính toàn vẹn. |

### 8.2. Quy ước API

Định hướng sử dụng API versioning:

```text
/api/v1/
```

Ví dụ endpoint:

| Method | Endpoint                               | Mục đích            |
| ------ | -------------------------------------- | ------------------- |
| POST   | `/api/v1/auth/register`                | Đăng ký             |
| POST   | `/api/v1/auth/login`                   | Đăng nhập           |
| POST   | `/api/v1/auth/refresh`                 | Refresh Token       |
| GET    | `/api/v1/patients/me`                  | Xem hồ sơ cá nhân   |
| GET    | `/api/v1/hospitals`                    | Danh sách bệnh viện |
| GET    | `/api/v1/facilities`                   | Danh sách cơ sở     |
| GET    | `/api/v1/departments`                  | Danh sách khoa      |
| GET    | `/api/v1/doctors`                      | Danh sách bác sĩ    |
| GET    | `/api/v1/services`                     | Danh sách dịch vụ   |
| GET    | `/api/v1/appointments/available-slots` | Lịch trống          |
| POST   | `/api/v1/bookings`                     | Tạo Booking         |
| POST   | `/api/v1/check-ins`                    | Check-in            |
| GET    | `/api/v1/queues/me`                    | Theo dõi hàng đợi   |

Đây là endpoint định hướng, không khẳng định toàn bộ API đã được xây dựng.

### 8.3. Quy ước Frontend

- Sử dụng TypeScript cho toàn bộ phần mã nguồn chính.
- Tách component theo chức năng.
- Tái sử dụng UI component.
- Tách API service khỏi UI.
- Sử dụng type/interface rõ ràng.
- Kiểm tra dữ liệu đầu vào.
- Có trạng thái loading, success và error.
- Không lưu thông tin bí mật trong mã nguồn.
- Không xem Route Guard là cơ chế bảo mật duy nhất.

### 8.4. Quy ước Git

Định hướng sử dụng Git Flow:

| Branch      | Mục đích                   |
| ----------- | -------------------------- |
| `main`      | Phiên bản ổn định.         |
| `develop`   | Nhánh tích hợp phát triển. |
| `feature/*` | Phát triển chức năng.      |
| `fix/*`     | Sửa lỗi.                   |
| `hotfix/*`  | Sửa lỗi khẩn cấp.          |
| `release/*` | Chuẩn bị phát hành.        |

Ví dụ:

```bash
git checkout develop

git checkout -b feature/patient-profile

git add .

git commit -m "feat: implement patient profile management"

git push origin feature/patient-profile
```

### 8.5. Conventional Commits

| Prefix      | Ý nghĩa                 |
| ----------- | ----------------------- |
| `feat:`     | Thêm chức năng          |
| `fix:`      | Sửa lỗi                 |
| `refactor:` | Tái cấu trúc            |
| `test:`     | Bổ sung kiểm thử        |
| `docs:`     | Cập nhật tài liệu       |
| `chore:`    | Công việc cấu hình      |
| `style:`    | Thay đổi định dạng code |
| `perf:`     | Tối ưu hiệu năng        |

### 8.6. Definition of Done

Một chức năng được xem là hoàn thành khi:

- [ ] Đáp ứng yêu cầu nghiệp vụ.
- [ ] Code tuân thủ cấu trúc dự án.
- [ ] Đã kiểm tra dữ liệu đầu vào.
- [ ] Đã kiểm tra phân quyền.
- [ ] Đã xử lý lỗi.
- [ ] Có kiểm thử phù hợp.
- [ ] API được cập nhật tài liệu.
- [ ] Không chứa thông tin bí mật trong source code.
- [ ] Build thành công.
- [ ] Đã được review và merge.

---

## 9. Kiểm thử

QUEUECARE cần kiểm thử ở cả cấp độ chức năng, nghiệp vụ, bảo mật và tính toàn vẹn dữ liệu.

### 9.1. Các loại kiểm thử

| Loại kiểm thử       | Công cụ                     | Mục tiêu                         |
| ------------------- | --------------------------- | -------------------------------- |
| Unit Testing        | JUnit 5                     | Kiểm tra nghiệp vụ độc lập.      |
| Mock Testing        | Mockito                     | Kiểm tra xử lý dependency.       |
| Integration Testing | Spring Boot Test            | Kiểm tra tích hợp Backend.       |
| API Testing         | Postman                     | Kiểm tra REST API.               |
| Database Testing    | PostgreSQL / H2             | Kiểm tra persistence; PostgreSQL test cần cấu hình environment riêng như mục 7.3. |
| Frontend Testing    | Công cụ phù hợp với Next.js | Kiểm tra component và giao diện. |
| Security Testing    | Postman / Automated Tests   | Kiểm tra xác thực và phân quyền. |
| Performance Testing | Công cụ phù hợp             | Kiểm tra tải và hiệu năng.       |

### 9.2. Các luồng nghiệp vụ cần kiểm thử

**Luồng 1: Authentication**

```text
Register
   |
   v
Login
   |
   v
Receive JWT
   |
   v
Access Protected API
   |
   v
Refresh Token
   |
   v
Logout
```

**Luồng 2: Booking**

```text
Select Hospital
   |
   v
Select Department
   |
   v
Select Doctor
   |
   v
Check Available Slot
   |
   v
Create Booking
   |
   v
Confirm Appointment
```

**Luồng 3: Check-in & Queue**

```text
Appointment
    |
    v
Check-in
    |
    v
Create Encounter
    |
    v
Generate Queue Ticket
    |
    v
Assign Waiting Area
    |
    v
Call Patient
    |
    v
In Service
    |
    v
Completed
```

**Luồng 4: Consultation & Diagnostics**

```text
Doctor Consultation
        |
        v
Create Service Order
        |
        v
Generate Service Task
        |
        v
Diagnostic Processing
        |
        v
Result Ready
        |
        v
Verify Result
        |
        v
Return to Doctor
        |
        v
Complete Encounter
```

### 9.3. Acceptance Criteria

| Mã     | Tiêu chí           | Kết quả mong đợi                              |
| ------ | ------------------ | --------------------------------------------- |
| AC-001 | Đăng ký            | Tạo tài khoản hợp lệ.                         |
| AC-002 | Đăng nhập          | Xác thực thành công.                          |
| AC-003 | Phân quyền         | Không truy cập vượt quyền.                    |
| AC-004 | Hospital Discovery | Xem được cơ sở đang hoạt động.                |
| AC-005 | Booking            | Không vượt công suất.                         |
| AC-006 | Check-in           | Xác nhận đúng bệnh nhân.                      |
| AC-007 | Queue              | Cập nhật đúng trạng thái.                     |
| AC-008 | Queue Transfer     | Chuyển hàng đợi hợp lệ.                       |
| AC-009 | Diagnostics        | Theo dõi được trạng thái xét nghiệm.          |
| AC-010 | Security           | Không truy cập trái phép dữ liệu.             |
| AC-011 | Audit              | Ghi nhận thao tác quan trọng.                 |
| AC-012 | Error Handling     | Trả lỗi phù hợp, không lộ thông tin nhạy cảm. |

### 9.4. Kiểm thử hiệu năng

Mục tiêu ban đầu:

- 95% request đọc thông thường phản hồi trong vòng 2 giây ở môi trường kiểm thử được xác định.
- Hỗ trợ phân trang.
- Không vượt công suất khi có nhiều yêu cầu đặt lịch đồng thời.
- Không tạo Queue Ticket trùng do xử lý đồng thời.
- Các thao tác chuyển trạng thái phải đảm bảo tính nhất quán.

---

## 10. Bảo mật và quyền riêng tư

Bảo mật là yêu cầu bắt buộc vì QUEUECARE xử lý thông tin tài khoản, hồ sơ bệnh nhân và dữ liệu liên quan đến quá trình khám chữa bệnh.

### 10.1. Authentication

- Sử dụng Spring Security.
- Sử dụng JWT Access Token.
- Hỗ trợ Refresh Token.
- Không lưu mật khẩu dạng văn bản thuần.
- Sử dụng BCrypt hoặc thuật toán băm mật khẩu phù hợp.
- Kiểm tra thời hạn và tính hợp lệ của Token.
- Không ghi Token vào log.

### 10.2. Authorization & RBAC

Hệ thống định hướng phân quyền theo Role và Scope.

**Các Role chính:**

| Role          | Quyền hạn                                    |
| ------------- | -------------------------------------------- |
| `ROLE_USER`   | Quản lý dữ liệu cá nhân.                     |
| `ROLE_ADMIN`  | Quản trị trong phạm vi được cấp.             |
| Doctor        | Nghiệp vụ bác sĩ, cần triển khai bổ sung.    |
| Receptionist  | Nghiệp vụ tiếp nhận, cần triển khai bổ sung. |
| Queue Staff   | Nghiệp vụ điều phối, cần triển khai bổ sung. |
| Medical Staff | Nghiệp vụ y tế, cần triển khai bổ sung.      |

**Các Scope quản trị:**

| Scope          | Phạm vi                                                 |
| -------------- | ------------------------------------------------------- |
| `SYSTEM`       | Quản lý toàn hệ thống.                                  |
| `ORGANIZATION` | Quản lý tổ chức và các cơ sở trực thuộc được phân công. |
| `FACILITY`     | Quản lý cơ sở y tế được phân công.                      |

### 10.3. Các nguyên tắc bảo mật bắt buộc

1. Mọi API bảo vệ phải kiểm tra quyền ở Backend.
2. Người dùng chỉ được truy cập dữ liệu thuộc quyền sở hữu.
3. ADMIN không được vượt phạm vi quản trị.
4. Người dùng không được tự nâng quyền.
5. Không tin tưởng User ID hoặc Scope do Client tự gửi.
6. Kiểm tra quyền sở hữu để phòng chống IDOR.
7. Không để lộ thông tin nhạy cảm trong API Response.
8. Sử dụng HTTPS trong môi trường triển khai thực tế.
9. Ghi Audit Log cho thao tác quản trị quan trọng.
10. Không commit `.env`, mật khẩu hoặc Secret Key.

### 10.4. Bảo vệ dữ liệu bệnh nhân

- Phân biệt tài khoản User và hồ sơ Patient.
- Giới hạn thông tin hiển thị theo vai trò.
- Không công khai thông tin bệnh án.
- Chỉ nhân viên được cấp quyền mới được truy cập dữ liệu nghiệp vụ tương ứng.
- Sử dụng dữ liệu giả lập trong môi trường phát triển và demo.
- Có cơ chế ghi nhận lịch sử thay đổi dữ liệu quan trọng.

---

## 11. Lộ trình phát triển

QUEUECARE được triển khai theo kế hoạch 12 giai đoạn, tổng cộng 69 ngày làm việc theo kế hoạch dự kiến.

### Tổng quan tiến độ

| Giai đoạn | Thời gian | Nội dung                             |
| --------- | --------- | ------------------------------------ |
| Phase 1   | Day 1–3   | Foundation & Identity & RBAC         |
| Phase 2   | Day 4–7   | Patient Profile                      |
| Phase 3   | Day 8–13  | Doctor, Department & Medical Service |
| Phase 4   | Day 14–19 | Appointment & Booking                |
| Phase 5   | Day 20–24 | Payment                              |
| Phase 6   | Day 25–29 | Check-in & Encounter                 |
| Phase 7   | Day 30–36 | Queue Management                     |
| Phase 8   | Day 37–42 | Consultation & Diagnostics           |
| Phase 9   | Day 43–47 | Notification & Dashboard             |
| Phase 10  | Day 48–56 | Frontend Development                 |
| Phase 11  | Day 57–62 | Integration & System Testing         |
| Phase 12  | Day 63–69 | Documentation & Deployment           |

### Phase 1: Foundation & Identity & RBAC

**Day 1–3**

- Kiểm thử API Foundation và Identity.
- Kiểm thử đăng ký, đăng nhập và đăng xuất.
- Kiểm thử JWT và Refresh Token.
- Kiểm thử đổi mật khẩu.
- Kiểm thử quản lý tài khoản.
- Kiểm thử USER và ADMIN.
- Kiểm tra các phạm vi SYSTEM, ORGANIZATION, FACILITY.
- Kiểm tra IDOR và truy cập trái quyền.
- Bổ sung automated tests.
- Chốt Foundation và Identity & RBAC.

### Phase 2: Patient Profile

**Day 4–7**

- Phân tích nghiệp vụ Patient Profile.
- Thiết kế Entity, ERD và DTO.
- Xây dựng Patient Entity và Repository.
- Xây dựng Service và Controller.
- Triển khai API tạo, xem và cập nhật hồ sơ.
- Xây dựng tìm kiếm bệnh nhân.
- Liên kết User với Patient.
- Kiểm thử quyền sở hữu và truy cập hồ sơ.

### Phase 3: Doctor, Department & Medical Service

**Day 8–13**

- Phân tích nghiệp vụ bác sĩ và chuyên khoa.
- Thiết kế cơ sở dữ liệu.
- Xây dựng Doctor Profile.
- Liên kết Doctor với Department và Facility.
- Quản lý Medical Service.
- Quản lý giá và thời lượng dịch vụ.
- Xây dựng lịch làm việc bác sĩ.
- Cấu hình năng lực tiếp nhận.
- Xây dựng API tìm kiếm bệnh viện, khoa, bác sĩ và dịch vụ.
- Kiểm thử toàn bộ module.

### Phase 4: Appointment & Booking

**Day 14–19**

- Phân tích Appointment và Booking.
- Thiết kế trạng thái lịch hẹn.
- Xây dựng Appointment Entity và API.
- Kiểm tra lịch khám còn trống.
- Kiểm soát công suất tiếp nhận.
- Xây dựng Booking API.
- Xử lý xác nhận, thay đổi và hủy lịch.
- Xây dựng chính sách đặt cọc và hoàn tiền.
- Xử lý No-show.
- Kiểm thử đặt trùng, hết chỗ và dữ liệu không hợp lệ.

### Phase 5: Payment

**Day 20–24**

- Thiết kế Payment, Deposit Policy và Payment Transaction.
- Xây dựng API tạo giao dịch.
- Quản lý trạng thái thanh toán.
- Tích hợp cổng thanh toán sandbox.
- Xử lý callback/webhook.
- Chống giao dịch trùng lặp.
- Kiểm thử thanh toán thành công, thất bại, timeout và hoàn tiền.

### Phase 6: Check-in & Encounter

**Day 25–29**

- Phân tích quy trình tiếp nhận.
- Thiết kế Encounter.
- Xây dựng API check-in.
- Hỗ trợ bệnh nhân có lịch hẹn và Walk-in.
- Quản lý Encounter.
- Ghi nhận thời gian đến.
- Xử lý bệnh nhân đến sớm, đến muộn và không có lịch.
- Kiểm thử Booking → Check-in → Encounter.

### Phase 7: Queue Management

**Day 30–36**

- Phân tích nghiệp vụ hàng đợi.
- Thiết kế Queue Ticket, Queue Station và Waiting Area.
- Xây dựng chức năng cấp số.
- Tạo Queue Ticket.
- Phân phối bệnh nhân đến khu vực chờ.
- Xây dựng gọi lượt và gọi trước lượt.
- Xử lý Skip và Queue Transfer.
- Xử lý No-show và Walk-in.
- Xây dựng quy tắc ưu tiên theo cấu hình và đánh giá của nhân viên y tế.
- Cập nhật hàng đợi theo thời gian thực bằng WebSocket hoặc công nghệ phù hợp.
- Kiểm thử tải đồng thời và điều phối.

### Phase 8: Consultation & Diagnostics

**Day 37–42**

- Thiết kế Service Order và Service Task.
- Xây dựng quy trình tiếp nhận vào phòng khám.
- Quản lý quá trình khám.
- Bác sĩ chỉ định xét nghiệm và dịch vụ.
- Quản lý hàng đợi xét nghiệm.
- Theo dõi lấy mẫu và xử lý kết quả.
- Xây dựng xác minh kết quả.
- Điều phối bệnh nhân quay lại bác sĩ.
- Kiểm thử Consultation → Diagnostics → Return to Doctor → Encounter Complete.

### Phase 9: Notification & Dashboard

**Day 43–47**

- Xây dựng thông báo lịch hẹn.
- Xây dựng thông báo check-in.
- Xây dựng thông báo gọi lượt.
- Cập nhật trạng thái hàng đợi.
- Dashboard tổng quan bệnh viện.
- Thống kê bệnh nhân và lịch hẹn.
- Theo dõi khu vực chờ và phòng khám.
- Theo dõi tiến độ xét nghiệm.
- Kiểm thử thông báo và phân quyền dữ liệu.

### Phase 10: Frontend Development

**Day 48–56**

- Khởi tạo Next.js và TypeScript.
- Xây dựng cấu trúc giao diện.
- Thiết lập Design System.
- Giao diện đăng ký và đăng nhập.
- Quản lý tài khoản và hồ sơ.
- Tìm kiếm bệnh viện, bác sĩ và dịch vụ.
- Xem lịch khám và đặt lịch.
- Thanh toán và quản lý lịch hẹn.
- Check-in và theo dõi hành trình khám.
- Theo dõi số thứ tự và khu vực chờ.
- Giao diện quản lý bác sĩ và nhân viên.
- Dashboard quản trị và thống kê.

### Phase 11: Integration & System Testing

**Day 57–62**

- Tích hợp Frontend với Backend API.
- Kiểm thử hành trình bệnh nhân.
- Kiểm thử Authentication và Authorization.
- Kiểm thử bảo mật và quyền sở hữu dữ liệu.
- Kiểm thử đặt lịch đồng thời.
- Kiểm thử cấp số thứ tự.
- Kiểm thử chuyển hàng đợi.
- Kiểm thử cập nhật trạng thái.
- Tối ưu API và Database.
- Sửa lỗi tích hợp.
- Regression Testing.

### Phase 12: Documentation & Deployment

**Day 63–69**

- Hoàn thiện SRS.
- Hoàn thiện ERD.
- Hoàn thiện API Documentation.
- Hoàn thiện tài liệu kiến trúc.
- Chuẩn bị dữ liệu demo.
- Chuẩn bị cấu hình môi trường.
- Bảo vệ biến môi trường và Secret.
- Triển khai Backend, Frontend và PostgreSQL.
- Kiểm thử sau triển khai.
- Hoàn thiện giao diện.
- Viết hướng dẫn sử dụng.
- Chuẩn bị kịch bản demo.
- Tổng kiểm tra và nghiệm thu.

### Theo dõi tiến độ

| Giai đoạn                            | Trạng thái  |
| ------------------------------------ | ----------- |
| Phase 1 – Foundation & Identity      | In Progress |
| Phase 2 – Patient Profile            | Planned     |
| Phase 3 – Doctor & Medical Service   | Planned     |
| Phase 4 – Appointment & Booking      | Planned     |
| Phase 5 – Payment                    | Planned     |
| Phase 6 – Check-in & Encounter       | Planned     |
| Phase 7 – Queue Management           | Planned     |
| Phase 8 – Consultation & Diagnostics | Planned     |
| Phase 9 – Notification & Dashboard   | Planned     |
| Phase 10 – Frontend                  | Planned     |
| Phase 11 – Integration Testing       | Planned     |
| Phase 12 – Deployment                | Planned     |

*Trạng thái trên là trạng thái kế hoạch ban đầu; cần cập nhật theo tiến độ thực tế của repository.*

---

## 12. Rủi ro và các vấn đề cần xác nhận

### 12.1. Rủi ro kỹ thuật

| Rủi ro                            | Mức độ     | Giải pháp                                       |
| --------------------------------- | ---------- | ----------------------------------------------- |
| Đặt lịch đồng thời vượt công suất | Cao        | Transaction, locking và kiểm soát concurrency.  |
| Tạo Queue Ticket trùng            | Cao        | Transaction và cơ chế chống xử lý lặp.          |
| Truy cập dữ liệu trái quyền       | Cao        | RBAC, Scope và kiểm tra quyền sở hữu ở Backend. |
| Sai lệch trạng thái hàng đợi      | Cao        | State Transition Validation.                    |
| Giao dịch thanh toán trùng        | Cao        | Idempotency và xác minh webhook.                |
| Phụ thuộc giữa các module         | Trung bình | Modular Monolith và interface rõ ràng.          |
| Dữ liệu xét nghiệm không đồng bộ  | Cao        | Quản lý trạng thái và lịch sử cập nhật.         |
| Phạm vi dự án quá lớn             | Cao        | Ưu tiên MVP và triển khai theo phase.           |
| Tích hợp hệ thống bên ngoài       | Trung bình | Sử dụng Adapter và Sandbox.                     |

### 12.2. Những vấn đề cần chốt trước khi triển khai

1. Quy tắc xác định công suất tiếp nhận của từng bác sĩ và phòng khám.
2. Quy tắc phân bổ bệnh nhân Walk-in và bệnh nhân đặt lịch.
3. Quy tắc ưu tiên trong hàng đợi.
4. Quy trình xử lý bệnh nhân No-show.
5. Chính sách đặt cọc, hủy lịch và hoàn tiền.
6. Cơ chế xác minh kết quả xét nghiệm.
7. Cách tổ chức Role và Permission cho nhân viên bệnh viện.
8. Cơ chế cập nhật Queue Realtime.
9. Quy trình lưu trữ và bảo vệ dữ liệu y tế.
10. Phương án tích hợp cổng thanh toán và Email/SMS.

### 12.3. Nguyên tắc nghiệp vụ không thay đổi

- Một Appointment không đồng nhất với một Encounter.
- Một Encounter có thể có nhiều Queue Ticket.
- Một Encounter có thể có nhiều Service Order.
- Một Service Order có thể có nhiều Service Task.
- Bệnh nhân Walk-in phải được kiểm tra khả năng tiếp nhận.
- Kết quả xét nghiệm cần được xác minh theo quy trình chuyên môn.
- Hệ thống không thay thế quyết định chuyên môn của nhân viên y tế.

---

## 13. Tài liệu dự án

Các tài liệu được tổ chức trong thư mục `docs/`.

| Tài liệu | Đường dẫn | Nội dung |
|---|---|---|
| Project audit | [docs/QUEUECARE_PROJECT_AUDIT.md](docs/QUEUECARE_PROJECT_AUDIT.md) | Snapshot audit lịch sử và trạng thái triển khai mới nhất, gồm giới hạn xác minh. |
| Hospital Discovery API contract | [docs/QUEUECARE_HOSPITAL_DISCOVERY_API_CONTRACT.md](docs/QUEUECARE_HOSPITAL_DISCOVERY_API_CONTRACT.md) | As-built status, contract history và các quyết định còn mở. |
| Hospital Discovery test plan | [docs/QUEUECARE_HOSPITAL_DISCOVERY_TEST_PLAN.md](docs/QUEUECARE_HOSPITAL_DISCOVERY_TEST_PLAN.md) | Kế hoạch kiểm thử Phase 3A và coverage đã thực hiện ở các phase sau. |
| Administrative User API contract | [docs/QUEUECARE_ADMIN_USER_API_CONTRACT.md](docs/QUEUECARE_ADMIN_USER_API_CONTRACT.md) | Pagination, sort và scope hiện tại cho danh sách admin user. |
| Implementation roadmap | [docs/QUEUECARE_IMPLEMENTATION_ROADMAP.md](docs/QUEUECARE_IMPLEMENTATION_ROADMAP.md) | Roadmap proposal cùng addendum trạng thái hiện tại; không tự cấp quyền bắt đầu phase. |
| Security hardening report | [docs/QUEUECARE_SECURITY_HARDENING.md](docs/QUEUECARE_SECURITY_HARDENING.md) | Báo cáo lịch sử sửa lỗi và xác minh H2. |
| API/Postman assets | `postman/*.postman_collection.json` | Collections hiện có; chưa được chạy trong lần cập nhật tài liệu này. |

OpenAPI metadata, security scheme và operation documentation hiện được cấu hình trong source. API docs JSON path `/api-docs` và Swagger UI entry `/swagger-ui.html` là các path cấu hình; **chưa xác minh OpenAPI JSON/UI runtime**. Không có tài liệu API Markdown tổng hợp riêng cho toàn bộ 45 operation.

---

## 14. Đóng góp

Mọi thành viên tham gia phát triển QUEUECARE cần tuân thủ quy trình làm việc thống nhất.

### Quy trình đóng góp

**Bước 1:** Cập nhật nhánh develop.

```bash
git checkout develop
git pull origin develop
```

**Bước 2:** Tạo nhánh chức năng.

```bash
git checkout -b feature/<module>-<description>
```

Ví dụ:

```bash
git checkout -b feature/patient-profile
```

**Bước 3:** Phát triển chức năng.

- Tuân thủ cấu trúc module.
- Tuân thủ quy tắc đặt tên.
- Kiểm tra quyền truy cập.
- Bổ sung kiểm thử.
- Cập nhật tài liệu nếu cần.

**Bước 4:** Commit code.

```bash
git add .
git commit -m "feat: implement patient profile"
```

**Bước 5:** Push branch.

```bash
git push origin feature/patient-profile
```

**Bước 6:** Tạo Pull Request vào `develop`.

Pull Request cần được review và kiểm tra trước khi merge.

---

## 15. Đội ngũ phát triển

| Thành viên | Vai trò                  | Trách nhiệm                                      |
| ---------- | ------------------------ | ------------------------------------------------ |
| Member 1   | Project Leader / Backend | Quản lý tiến độ, kiến trúc và Backend.           |
| Member 2   | Backend Developer        | Identity, Patient Profile và quản lý tài khoản.  |
| Member 3   | Backend Developer        | Hospital, Doctor, Department và Medical Service. |
| Member 4   | Backend Developer        | Appointment, Booking và Payment.                 |
| Member 5   | Backend Developer        | Check-in, Encounter và Queue Management.         |
| Member 6   | Frontend Developer       | Next.js, giao diện bệnh nhân và quản trị.        |

*Bảng phân công trên là phương án tham khảo, có thể thay đổi theo số lượng thành viên và phân công thực tế của nhóm.*

---

## 16. Giấy phép

Dự án QUEUECARE hiện đang trong giai đoạn phát triển và hoàn thiện.

Giấy phép sử dụng và phân phối mã nguồn sẽ được cập nhật sau khi nhóm thống nhất.

---

\<p align="center">

**QUEUECARE – Smarter Healthcare, Better Patient Experience.**

*Connecting Patients. Simplifying Booking. Optimizing Hospital Flow.*

\</p>

---

**Project:** QUEUECARE
**Document:** README.md
**Version:** 1.0
**Status:** Proposed / Under Development
**Backend:** Java 17 – Spring Boot
**Frontend:** Next.js – TypeScript
**Database:** PostgreSQL
**Architecture:** Modular Monolith
