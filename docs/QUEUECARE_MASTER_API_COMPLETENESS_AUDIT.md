# QUEUECARE — Current API Completeness Audit

**Ngày audit:** 2026-12-21  
**Phương pháp:** đọc tĩnh source, cấu hình, test source, OpenAPI source và metadata route trong Postman.  
**Phạm vi ghi nhận:** chỉ cập nhật báo cáo này; không sửa source, không chạy ứng dụng/test/Postman, không kết nối hoặc đọc database, không đọc giá trị secrets, không commit/push.

> Một bản audit cùng tên có sẵn trong workspace nhưng ghi ngày 2027-01-22, sau ngày audit hiện tại. Báo cáo này thay thế bản đó và chỉ sử dụng bằng chứng kiểm tra lại trong source hiện tại.

## 1. Kết luận điều hành

- Có **45 HTTP operations** trong **9 REST controllers**: 17 GET, 11 POST, 3 PUT, 11 PATCH, 3 DELETE. `DetailedApiDocumentation` khai báo 45 operations và có assertion về số lượng đó.
- Có vertical slice cho **Organization, Facility, Department, Identity/Authentication/Admin User và Patient Profile**. Đây là API code đã có thật, không chỉ tài liệu.
- Hospital Discovery hiện được cung cấp qua public GET/filter trên Organization, Facility và Department; không có controller/module `/api/v1/discovery/**` riêng.
- Service Catalog có tài liệu contract/data-model, nhưng **chưa có production Entity/Repository/Service/Controller/DTO**. Các API ghi trong tài liệu Catalog là **DESIGNED ONLY**, không phải endpoint đang chạy.
- Doctor/Staff, Schedule, Appointment/Booking, Check-in/Queue, Clinical Workflow, Payment/Billing, Notification và Reporting chưa có production API/data model.
- Có **27 test source files, 152 test annotations**. Đây là số lượng trong source, **không phải** kết quả test. Audit này không chạy test.
- Ba Postman collections có metadata request phù hợp với 45 operations hiện có; **chưa chạy request**, chưa xác minh target URL, account/secret trong environment, persistence hay response thực tế.
- Cấu hình source khai báo Java toolchain 17, Spring Boot 4.2.0, Gradle 9.9.4 và PostgreSQL. **Java runtime, ứng dụng, PostgreSQL, OpenAPI runtime và Postman đều chưa được xác minh trong audit này.**

**Verdict:** Có thể tiếp tục chuẩn bị Postman và review contract, nhưng **chưa nên OWNER nghiệm thu end-to-end**. Cần xử lý các quyết định/phát hiện P0, có môi trường kiểm thử cô lập, rồi mới chạy và xác nhận collection. Toàn bộ roadmap chức năng bên dưới phải hoàn thành trước khi có thể coi QUEUECARE là backend nghiệp vụ end-to-end.

## 2. Cách đọc trạng thái

| Trạng thái | Ý nghĩa trong báo cáo |
|---|---|
| **COMPLETE** | Có đủ code và bằng chứng xác minh cần thiết cho tiêu chí đang xét. Không gán trạng thái này chỉ dựa trên tên file hoặc tài liệu. |
| **PARTIALLY COMPLETE** | Có một phần/vertical slice source, nhưng còn thiếu khả năng nghiệp vụ hoặc chưa đủ bằng chứng để nghiệm thu. |
| **DESIGNED ONLY** | Có contract/model/roadmap trong tài liệu nhưng không có production implementation. |
| **NOT IMPLEMENTED** | Không tìm thấy production API/data implementation trong source đã kiểm tra. |
| **NOT VERIFIED** | Cần chạy ứng dụng/test/Postman hoặc xác minh database/deployment; việc audit này không thực hiện. |

Trong bảng API, trạng thái **PARTIALLY COMPLETE** có nghĩa source mapping và xử lý của API hiện hữu đã được tìm thấy; runtime chưa kiểm tra. Status code là status khai báo trong controller/OpenAPI source, không phải HTTP response đã quan sát.

## 3. Tổng quan module và mức độ hoàn thiện

| Module/khả năng | Entity | Repository | Service | Controller/API | DTO/Validation | Authorization | Test/OpenAPI/Postman source | Đánh giá |
|---|---:|---:|---:|---:|---:|---:|---|---|
| Foundation, response/error, health, pagination | Một mapped superclass và common types | — | — | 2 health routes; exception advice | Có envelope và validation API | Security filter chain; route health công khai | Test/OpenAPI/collection có source; chưa chạy | **PARTIALLY COMPLETE** |
| Organization | Có | Có | Có | CRUD-like, status, discovery | Có | Public GET; write admin theo scope | Integration/unit/OpenAPI/Postman source | **PARTIALLY COMPLETE** |
| Facility | Có, FK tới Organization | Có | Có | CRUD-like, status, discovery/by organization | Có | Public GET; write theo scope | Integration/unit/OpenAPI/Postman source | **PARTIALLY COMPLETE** |
| Department | Có, FK tới Facility | Có | Có | CRUD-like, status, discovery/by facility | Có | Public GET; write theo scope | Integration/unit/OpenAPI/Postman source | **PARTIALLY COMPLETE** |
| Identity/Authentication | Account, RefreshToken | Có | Có | register/login/refresh/logout/me/password/profile | Có; một số Admin DTO thiếu message tiếng Việt | JWT, BCrypt, role/scope | HTTP/security tests và Postman source | **PARTIALLY COMPLETE** |
| Account/RBAC/Administrative User | Account, role enum/collection, admin scope | Có | Có | list/detail/create/update/status/roles/reset | Có; validation locale chưa nhất quán | ROLE_ADMIN + scope service checks | HTTP/concurrency/security tests; Postman source | **PARTIALLY COMPLETE** |
| Patient Management | PatientProfile | Có | Có | Self-service + System Admin profile APIs | Có | Owner scope; System Admin cho admin API | HTTP/IDOR tests; Postman source | **PARTIALLY COMPLETE** |
| Hospital Discovery | Dùng Organization/Facility/Department | Reuse các repository hiện hữu | Reuse service hiện hữu | 8 public GET/filter; không có `/discovery` riêng | Query contract có giới hạn | Anonymous GET | Repository/API tests; Postman source | **PARTIALLY COMPLETE** |
| Service Catalog | Không có trong production | Không có | Không có | Không có | Tài liệu proposal | Chưa triển khai | Tài liệu API/model; chưa có test runtime | **DESIGNED ONLY** |
| Doctor & Staff | Không tìm thấy | Không tìm thấy | Không tìm thấy | Không tìm thấy | Không tìm thấy | Không có vai trò lâm sàng | Không có | **NOT IMPLEMENTED** |
| Schedule/Resource/Availability | Không tìm thấy | Không tìm thấy | Không tìm thấy | Không tìm thấy | Không tìm thấy | Không có | Không có | **NOT IMPLEMENTED** |
| Appointment/Booking | Không tìm thấy | Không tìm thấy | Không tìm thấy | Không tìm thấy | Không tìm thấy | Không có | Không có | **NOT IMPLEMENTED** |
| Check-in & Queue | Không tìm thấy | Không tìm thấy | Không tìm thấy | Không tìm thấy | Không tìm thấy | Không có | Không có | **NOT IMPLEMENTED** |
| Clinical Workflow/Encounter/Diagnostics | Không tìm thấy | Không tìm thấy | Không tìm thấy | Không tìm thấy | Không tìm thấy | Không có | Không có | **NOT IMPLEMENTED** |
| Payment/Billing/Deposit/Refund | Không tìm thấy | Không tìm thấy | Không tìm thấy | Không tìm thấy | Không tìm thấy | Không có | Không có | **NOT IMPLEMENTED** |
| Notification | Không tìm thấy | Không tìm thấy | Không tìm thấy | Không tìm thấy | Không tìm thấy | Không có | Không có | **NOT IMPLEMENTED** |
| Audit & Reporting | AuditRecord và audit service cho một số thao tác | Có | Ghi audit một số event | Không có API tra cứu audit/report/dashboard | Không có query response contract | Audit được gọi từ một số service | Có một số audit tests; không có API collection riêng | **PARTIALLY COMPLETE** |
| OpenAPI/Swagger | — | — | Operation customizer | Springdoc-generated routes, ngoài 45 controller operations | DTO schema/response documentation source | Bearer JWT được gắn theo controller/method classifier | Có runtime test source; chưa chạy/render | **PARTIALLY COMPLETE / NOT VERIFIED** |

### Đã đọc trong source: cấu trúc persistence

Có 7 JPA entity: `Account`, `RefreshToken`, `AuditRecord`, `Organization`, `Facility`, `Department`, `PatientProfile`.

- JPA relationships: `Facility → Organization`, `Department → Facility`, `PatientProfile → Account`, `RefreshToken → Account`.
- Role là `AccountRole` enum lưu bằng `@ElementCollection` trong `account_roles`; chưa có Entity Role/Permission riêng.
- `Account.organizationId`, `Account.facilityId`, `AuditRecord.actorUserId`/scope IDs là UUID scalar, không phải JPA association/FK trong các Entity đã đọc.
- Có unique constraints cho account email, refresh-token hash, organization name/email, facility name theo organization, department name theo facility, patient code. Không thấy `@Version` cho các nghiệp vụ CRUD thông thường.
- Các API DELETE master data là **soft-deactivate** sang `INACTIVE`, trả 204; không hard-delete.
- `ddl-auto=update`; không tìm thấy SQL/migration file hoặc Flyway/Liquibase trong workspace.
- Service Catalog Entity/model trong tài liệu không xuất hiện trong production source. Không có relationship/database schema thực tế tương ứng để xác minh.

## 4. Danh sách toàn bộ HTTP API hiện có

**Ký hiệu response:** `A<T>` = `ApiResponse<T>`; `Page<T>` = `PageResponse<T>`; lỗi thông thường dùng `ApiErrorResponse`. Body DTO/response DTO và success/error status dưới đây lấy từ Controller/DTO/OpenAPI source.

| # | Method và URL | Chức năng | Role/scope | Request/query → response | Status khai báo (success; lỗi) | Trạng thái / Postman |
|---:|---|---|---|---|---|---|
| 1 | `GET /api/v1/health` | Liveness của ứng dụng, không kiểm tra DB | Public | Không → `A<Map<String,String>>` | 200; — | PARTIALLY COMPLETE; collection có |
| 2 | `GET /api/v1/health/readiness` | Kiểm tra datasource | Public | Không → `A<Map>` khi sẵn sàng; `ApiErrorResponse` khi lỗi | 200, 503 | PARTIALLY COMPLETE; collection có |
| 3 | `POST /api/v1/auth/register` | Tạo account USER | Public | `RegisterRequest` → `A<AccountResponse>` | 201; 400, 409, 500 | PARTIALLY COMPLETE; collection có |
| 4 | `POST /api/v1/auth/login` | Đăng nhập và phát access/refresh token | Public | `LoginRequest` → `A<TokenResponse>` | 200; 400, 401, 403, 500 | PARTIALLY COMPLETE; collection có |
| 5 | `POST /api/v1/auth/refresh` | Rotate refresh token và phát cặp token mới | Public | `TokenRequest` → `A<TokenResponse>` | 200; 400, 401, 500 | PARTIALLY COMPLETE; collection có |
| 6 | `POST /api/v1/auth/logout` | Thu hồi refresh token và session của account hiện tại | JWT | `TokenRequest` → `A<Void>` | 200; 400, 401, 500 | PARTIALLY COMPLETE; collection có |
| 7 | `GET /api/v1/auth/me` | Lấy account hiện tại | JWT | Không → `A<AccountResponse>` | 200; 401, 500 | PARTIALLY COMPLETE; collection có |
| 8 | `PATCH /api/v1/auth/change-password` | Đổi mật khẩu, thu hồi session cũ | JWT | `ChangePasswordRequest` → `A<AccountResponse>` | 200; 400, 401, 404, 500 | PARTIALLY COMPLETE; collection có |
| 9 | `PATCH /api/v1/auth/me` | Cập nhật tên/phone account hiện tại | JWT | `UpdateProfileRequest` → `A<AccountResponse>` | 200; 400, 401, 404, 500 | PARTIALLY COMPLETE; collection có |
| 10 | `GET /api/v1/admin/users` | Liệt kê account có phân trang theo admin scope | ROLE_ADMIN; SYSTEM/ORGANIZATION/FACILITY scope | Query `page,size,sort` → `A<Page<AccountResponse>>` | 200; 400, 401, 403, 500 | PARTIALLY COMPLETE; collection có |
| 11 | `GET /api/v1/admin/users/{id}` | Chi tiết account trong scope | ROLE_ADMIN; scope | Path UUID → `A<AccountResponse>` | 200; 400, 401, 403, 404, 500 | PARTIALLY COMPLETE; collection có |
| 12 | `POST /api/v1/admin/users` | Admin tạo account/user | ROLE_ADMIN; tạo ROLE_ADMIN chỉ SYSTEM ADMIN | `AdminCreateUserRequest` → `A<AccountResponse>` | 201; 400, 401, 403, 409, 500 | PARTIALLY COMPLETE; collection có |
| 13 | `PATCH /api/v1/admin/users/{id}` | Cập nhật tên/phone account trong scope | ROLE_ADMIN; scope | `AdminUpdateUserRequest` → `A<AccountResponse>` | 200; 400, 401, 403, 404, 500 | PARTIALLY COMPLETE; collection có |
| 14 | `PATCH /api/v1/admin/users/{id}/status` | Thay đổi trạng thái account; chặn self-change và khóa System Admin cuối | ROLE_ADMIN; scope | `StatusRequest` → `A<AccountResponse>` | 200; 400, 401, 403, 404, 409, 500 | PARTIALLY COMPLETE; collection có |
| 15 | `PATCH /api/v1/admin/users/{id}/roles` | Gán role và admin scope | SYSTEM ADMIN | `RolesRequest` → `A<AccountResponse>` | 200; 400, 401, 403, 404, 409, 500 | PARTIALLY COMPLETE; collection có |
| 16 | `POST /api/v1/admin/users/{id}/reset-password` | Admin đặt mật khẩu mới, thu hồi session | ROLE_ADMIN; scope | `ResetPasswordRequest` → `A<AccountResponse>` | 200; 400, 401, 403, 404, 500 | PARTIALLY COMPLETE; collection có |
| 17 | `POST /api/v1/organizations` | Tạo Organization | SYSTEM ADMIN | `OrganizationRequest` → `A<OrganizationResponse>` | 201; 400, 401, 403, 409, 500 | PARTIALLY COMPLETE; collection có |
| 18 | `GET /api/v1/organizations` | Tìm/list Organization active | Public | Query `keyword,page,size,sort` → `A<Page<OrganizationResponse>>` | 200; 400, 500 | PARTIALLY COMPLETE; collection có |
| 19 | `GET /api/v1/organizations/{id}` | Chi tiết Organization active | Public | UUID → `A<OrganizationResponse>` | 200; 400, 404, 500 | PARTIALLY COMPLETE; collection có |
| 20 | `PUT /api/v1/organizations/{id}` | Cập nhật Organization | SYSTEM ADMIN hoặc admin đúng org scope | `OrganizationRequest` → `A<OrganizationResponse>` | 200; 400, 401, 403, 404, 409, 500 | PARTIALLY COMPLETE; collection có |
| 21 | `PATCH /api/v1/organizations/{id}/status` | Đặt ACTIVE/INACTIVE | Admin đúng scope | `StatusUpdateRequest` → `A<OrganizationResponse>` | 200; 400, 401, 403, 404, 500 | PARTIALLY COMPLETE; collection có |
| 22 | `DELETE /api/v1/organizations/{id}` | Deactivate Organization (không hard-delete) | Admin đúng scope | UUID → không body | 204; 401, 403, 404, 500 | PARTIALLY COMPLETE; collection có |
| 23 | `POST /api/v1/facilities` | Tạo Facility thuộc Organization | SYSTEM/ORGANIZATION ADMIN trong scope | `FacilityRequest` → `A<FacilityResponse>` | 201; 400, 401, 403, 404, 409, 500 | PARTIALLY COMPLETE; collection có |
| 24 | `GET /api/v1/facilities` | Tìm/list Facility active | Public | Query `keyword,address,page,size,sort` → `A<Page<FacilityResponse>>` | 200; 400, 500 | PARTIALLY COMPLETE; collection có |
| 25 | `GET /api/v1/facilities/{id}` | Chi tiết Facility active dưới Organization active | Public | UUID → `A<FacilityResponse>` | 200; 400, 404, 500 | PARTIALLY COMPLETE; collection có |
| 26 | `GET /api/v1/organizations/{organizationId}/facilities` | List/search Facility theo Organization | Public | UUID; `keyword,address,page,size,sort` → `A<Page<FacilityResponse>>` | 200; 400, 404, 500 | PARTIALLY COMPLETE; collection có |
| 27 | `PUT /api/v1/facilities/{id}` | Cập nhật Facility và parent Organization | Admin; cần quyền trên cả org hiện tại và đích | `FacilityRequest` → `A<FacilityResponse>` | 200; 400, 401, 403, 404, 409, 500 | PARTIALLY COMPLETE; collection có |
| 28 | `PATCH /api/v1/facilities/{id}/status` | Đặt ACTIVE/INACTIVE | Admin đúng facility/org scope | `StatusUpdateRequest` → `A<FacilityResponse>` | 200; 400, 401, 403, 404, 500 | PARTIALLY COMPLETE; collection có |
| 29 | `DELETE /api/v1/facilities/{id}` | Deactivate Facility | Admin đúng scope | UUID → không body | 204; 401, 403, 404, 500 | PARTIALLY COMPLETE; collection có |
| 30 | `POST /api/v1/departments` | Tạo Department thuộc Facility | Admin đúng facility/org scope | `DepartmentRequest` → `A<DepartmentResponse>` | 201; 400, 401, 403, 404, 409, 500 | PARTIALLY COMPLETE; collection có |
| 31 | `GET /api/v1/departments` | Tìm/list Department active dưới hierarchy active | Public | Query `keyword,page,size,sort` → `A<Page<DepartmentResponse>>` | 200; 400, 500 | PARTIALLY COMPLETE; collection có |
| 32 | `GET /api/v1/departments/{id}` | Chi tiết Department active dưới hierarchy active | Public | UUID → `A<DepartmentResponse>` | 200; 400, 404, 500 | PARTIALLY COMPLETE; collection có |
| 33 | `PUT /api/v1/departments/{id}` | Cập nhật Department/Facility relationship | Admin đúng scope trên Facility hiện tại và đích | `DepartmentRequest` → `A<DepartmentResponse>` | 200; 400, 401, 403, 404, 409, 500 | PARTIALLY COMPLETE; collection có |
| 34 | `PATCH /api/v1/departments/{id}/status` | Đặt ACTIVE/INACTIVE | Admin đúng scope | `StatusUpdateRequest` → `A<DepartmentResponse>` | 200; 400, 401, 403, 404, 500 | PARTIALLY COMPLETE; collection có |
| 35 | `DELETE /api/v1/departments/{id}` | Deactivate Department | Admin đúng scope | UUID → không body | 204; 401, 403, 404, 500 | PARTIALLY COMPLETE; collection có |
| 36 | `GET /api/v1/facilities/{facilityId}/departments` | List/search Department theo Facility | Public | UUID; `keyword,page,size,sort` → `A<Page<DepartmentResponse>>` | 200; 400, 404, 500 | PARTIALLY COMPLETE; collection có |
| 37 | `POST /api/v1/patients` | Tạo Patient Profile cho account hiện tại | ROLE_USER; owner lấy từ JWT | `PatientProfileCreateRequest` → `A<PatientProfileResponse>` | 201; 400, 401, 403, 500 | PARTIALLY COMPLETE; collection có |
| 38 | `GET /api/v1/patients` | Liệt kê profile của account hiện tại | ROLE_USER; owner | Query Spring `page,size,sort` → `A<Page<PatientProfileResponse>>` | 200; 400, 401, 403, 500 | PARTIALLY COMPLETE; collection có |
| 39 | `GET /api/v1/patients/{id}` | Đọc profile của chính owner | ROLE_USER; owner | UUID → `A<PatientProfileResponse>` | 200; 400, 401, 403, 404, 500 | PARTIALLY COMPLETE; collection có |
| 40 | `PATCH /api/v1/patients/{id}` | Cập nhật các field profile được phép | ROLE_USER; owner | `PatientProfileUpdateRequest` → `A<PatientProfileResponse>` | 200; 400, 401, 403, 404, 500 | PARTIALLY COMPLETE; collection có |
| 41 | `GET /api/v1/admin/patients` | Liệt kê mọi Patient Profile | ROLE_ADMIN và SYSTEM admin scope | Query Spring `page,size,sort` → `A<Page<PatientProfileResponse>>` | 200; 400, 401, 403, 500 | PARTIALLY COMPLETE; collection có |
| 42 | `GET /api/v1/admin/patients/{id}` | Đọc Patient Profile | ROLE_ADMIN và SYSTEM admin scope | UUID → `A<PatientProfileResponse>` | 200; 400, 401, 403, 404, 500 | PARTIALLY COMPLETE; collection có |
| 43 | `POST /api/v1/admin/patients` | Tạo profile gắn account chỉ định | ROLE_ADMIN và SYSTEM admin scope | `AdminPatientProfileCreateRequest` → `A<PatientProfileResponse>` | 201; 400, 401, 403, 404, 500 | PARTIALLY COMPLETE; collection có |
| 44 | `PATCH /api/v1/admin/patients/{id}` | Admin cập nhật profile | ROLE_ADMIN và SYSTEM admin scope | `PatientProfileUpdateRequest` → `A<PatientProfileResponse>` | 200; 400, 401, 403, 404, 500 | PARTIALLY COMPLETE; collection có |
| 45 | `PATCH /api/v1/admin/patients/{id}/status` | Đổi trạng thái profile | ROLE_ADMIN và SYSTEM admin scope | `PatientProfileStatusRequest` → `A<PatientProfileResponse>` | 200; 400, 401, 403, 404, 500 | PARTIALLY COMPLETE; collection có |

`/api-docs`, `/api-docs/**`, `/swagger-ui.html`, `/swagger-ui/**` là routes do Springdoc/static resources cung cấp, không phải controller operations trong tổng số 45. Cấu hình hiện khai báo OpenAPI JSON tại `/api-docs` và Swagger UI tại `/swagger-ui.html`; khả năng truy cập/runtime **NOT VERIFIED**.

### Query rules tìm thấy trong source

- Discovery GETs: `page=0`, `size=20`, size 1–100; sort chỉ `name,asc` hoặc `name,desc`. Keyword/address trim, không phân biệt hoa thường, giới hạn độ dài và escape ký tự LIKE. Repeated scalar values trả 400.
- Admin User list: có parser riêng và allowlist sort field, hỗ trợ repeatable `sort`; size tối đa 100.
- Patient list dùng Spring `Pageable`, không có allowlist property sort riêng. Repository owner list dùng thứ tự `createdAt` giảm dần trong khi OpenAPI mô tả default `createdAt,asc`; hợp đồng/thứ tự hiệu lực cần xác nhận.

## 5. Danh sách API còn thiếu

Các endpoint dưới đây là **nhu cầu/roadmap**, không phải mapping hiện hữu. Path ví dụ trong tài liệu Service Catalog chỉ là proposal và cần duyệt trước khi coi là contract.

| Module | Nhóm endpoint/operation cần có trước khi workflow tương ứng hoàn chỉnh | Trạng thái |
|---|---|---|
| Foundation/API | CORS allowlist theo môi trường, metrics/monitoring nếu yêu cầu, request correlation/log policy hoàn chỉnh | NOT VERIFIED / thiếu một phần |
| Authentication | Verify email/account activation; quên/đặt lại mật khẩu self-service; account recovery/MFA nếu được yêu cầu | NOT IMPLEMENTED |
| Account/RBAC | Role/permission catalog hoặc quyết định chính thức dùng enum; danh sách role/scope; login throttling/lockout | PARTIALLY COMPLETE / NOT IMPLEMENTED |
| Patient | Search patient theo quyền/scoped staff; patient relationship/guardian; merge/deactivate policy rõ ràng; tránh lộ PII; chưa có medical history | NOT IMPLEMENTED ngoài profile hiện tại |
| Service Catalog | CRUD category/service definition, facility offering, department mapping, price/version/history, public discovery | DESIGNED ONLY |
| Doctor & Staff | Provider/staff profile; liên kết account, organization/facility/department/specialty; lịch và trạng thái làm việc | NOT IMPLEMENTED |
| Schedule/Availability | Resource, lịch làm việc/nghỉ, slot/availability query, capacity và chống overbooking | NOT IMPLEMENTED |
| Appointment/Booking | Availability lookup, hold/confirm, read detail/list, reschedule/cancel, idempotency và state transitions | NOT IMPLEMENTED |
| Check-in/Queue | Eligibility check, QR/booking-code check-in, walk-in, ticket create/read/call/skip/transfer/complete/no-show | NOT IMPLEMENTED |
| Clinical Workflow | Encounter create/detail/status; order/task; patient flow; return-to-doctor | NOT IMPLEMENTED |
| Laboratory/Diagnostics | Order, specimen/task lifecycle, result, verify/review và liên kết encounter | NOT IMPLEMENTED |
| Payment/Billing | Deposit policy, payment intent/callback/status, idempotency, refund request/transaction/ledger | NOT IMPLEMENTED |
| Notification | Preference, event notification, delivery/retry/status | NOT IMPLEMENTED |
| Audit/Reporting | Scoped audit search; operational metrics/dashboard/report/ETA | NOT IMPLEMENTED ngoài ghi audit một số thao tác |

Không thấy duplicate controller route collision. Các path có chung resource nhưng khác mục đích (ví dụ `GET/PATCH /auth/me`, self-service `/patients` với admin `/admin/patients`) là phân tách hợp lý. DELETE master-data được định nghĩa là deactivation; không xem thiếu hard-delete là lỗi nếu policy soft-delete được OWNER xác nhận.

## 6. Hợp đồng, validation, security và lỗi

### API contract/response

- Thành công dùng `ApiResponse(success,message,data,timestamp)`; lỗi dùng `ApiErrorResponse(success,message,data,errors,timestamp,path)`.
- DTO tách khỏi Entity; Account response không có password hash.
- OpenAPI customizer ghi summary/description, path/query params, success/error status và Bearer security; `DetailedApiDocumentation` kiểm tra số operations bằng 45.
- OpenAPI runtime JSON, response schema thực tế và Swagger UI chưa được fetch/render trong audit.

### Validation và lỗi cần xử lý

- DTO Organization/Facility/Department, auth cơ bản và Patient Profile có Jakarta Validation; một số thông báo đã là tiếng Việt.
- `AdminCreateUserRequest`, `AdminUpdateUserRequest`, `RolesRequest`, `StatusRequest`, `ResetPasswordRequest` dùng constraint nhưng nhiều annotation không khai báo message tiếng Việt, do đó thông báo mặc định có thể là tiếng Anh.
- `DiscoveryQuerySupport` ném message tiếng Anh như “Invalid discovery pagination”, “Only name sorting is supported”, và `GlobalExceptionHandler` trả nguyên message trong `errors`. Đây là lệch yêu cầu thông báo lỗi tiếng Việt.
- Admin User query parser cũng cần rà soát message/field mapping so với API error contract.
- Global handler có xử lý validation, query/type mismatch, unreadable JSON, not found, duplicate, business, authorization denied, integrity violation và generic exception. Security filter chain tự tạo 401/403 JSON.
- Cần test thực tế charset/escaping/schema error, status code và trường `path`; source chưa chứng minh mọi lỗi đều có cùng contract qua security filter và controller advice.

### Security/RBAC

- Có Spring Security stateless, JWT filter, BCrypt strength 12, access token có hạn dùng, refresh token random lưu hash; session version hỗ trợ revoke access session.
- Role source hiện chỉ `ROLE_USER`, `ROLE_ADMIN`; admin scope là `SYSTEM`, `ORGANIZATION`, `FACILITY`. Chưa có role `DOCTOR`, `NURSE`, `RECEPTIONIST`, `LAB_STAFF` hoặc Permission entity.
- Đăng ký công khai tạo account USER; account mặc định ACTIVE trong source. `PENDING_VERIFICATION` tồn tại nhưng không thấy luồng xác minh email. Có audit failed login nhưng không thấy rate limiter/lockout tự động.
- Người dùng chỉ xem profile thuộc account; Admin Patient API yêu cầu System Admin trong service. Admin User list/detail thao tác theo scope.
- **Phát hiện scope:** `FacilityService.update` kiểm tra quyền trên Facility hiện tại, rồi gọi kiểm tra quyền Organization đích với `facilityId=null`. `AuthorizationService.ensureFacilityScope` không cho FACILITY ADMIN quản lý Organization khi không có facility ID. Vì vậy FACILITY ADMIN có thể bị từ chối cập nhật chính Facility của mình dù API contract mô tả facility scope; cần quyết định và regression test.
- **PII:** public `OrganizationResponse`/`FacilityResponse` chứa email/phone. OWNER cần duyệt rõ các field nào được anonymous discovery trả về.
- Không có CORS allowlist, TLS termination, secret manager, edge rate limiting hoặc network policy nào được xác minh trong scope source này. Không kết luận chúng vắng mặt ở deployment.

## 7. Database, transaction và runtime readiness

| Hạng mục | Bằng chứng source | Kết quả audit |
|---|---|---|
| Java/Framework | `build.gradle`: toolchain Java 17, Spring Boot 4.2.0; Gradle wrapper 9.9.4 | Khai báo source; Java đang chạy thực tế NOT VERIFIED |
| Datasource | `application.properties`: PostgreSQL URL/driver, username/password qua `QUEUECARE_DB_USERNAME`/`QUEUECARE_DB_PASSWORD` với defaults | Chỉ đọc cấu hình; **không kết nối DB** |
| JWT startup | `queuecare.jwt.secret=${QUEUECARE_JWT_SECRET}`; `JwtService` yêu cầu secret tối thiểu 32 ký tự | Không đọc env/secret; không khởi động app |
| Schema | `spring.jpa.hibernate.ddl-auto=update`; không tìm migration SQL/Flyway/Liquibase | Phù hợp thử local có kiểm soát, không phải quản lý schema release/production |
| PostgreSQL persistence test | `PostgreSqlPersistenceIntegrationTest` chỉ bật khi `DB_URL` match JDBC URL, nhưng test không override datasource URL; normal `application.properties` dùng URL cố định `jdbc:postgresql://localhost:5432/queuecare` | **P0 safety gap:** condition `DB_URL` chỉ bật test, không chọn/khóa target datasource. Không chạy test này cho đến khi datasource được cô lập tường minh |
| H2 | Có H2 test runtime và các test integration khai báo in-memory datasource riêng | Source tồn tại; test không được chạy trong audit này |
| Transactions | Các write service dùng `@Transactional`, đọc dùng `readOnly` ở nhiều luồng; last-System-Admin query dùng pessimistic lock | Source hiện diện; không khẳng định runtime/DB concurrency đã đạt |
| Concurrent write chung | Không thấy `@Version` trên master data/profile; duplicate checks trước insert cộng DB unique constraints | Chưa có concurrency proof toàn hệ thống; race có thể đưa lỗi constraint về 409 |
| Database runtime/data | Không truy vấn, không thử credentials, không migration | **NOT VERIFIED** |
| HTTP runtime/Postman | Không start app, gọi endpoint hoặc chạy collection | **NOT VERIFIED** |

## 8. Test source và Postman

### Test source

- Kiểm kê tĩnh: **27 Java test files, 152 `@Test`/test annotations**.
- Có unit/security tests cho Authentication/JWT/session revoke, Admin User scoping/last-admin, master data service, Patient Profile ownership, discovery query, OpenAPI và validation.
- HTTP integration test source sử dụng MockMvc cho Authentication, Admin User, Discovery/master data, Patient Profile. Có PostgreSQL test riêng nhưng điều kiện/datasource không an toàn để kích hoạt tự động như hiện tại.
- Có H2 OpenAPI runtime integration test source, nhưng chưa chạy trong audit.
- **Không chạy Gradle test/build** theo giới hạn; không báo PASS/FAIL/SKIP.

### Postman

Các collection metadata thấy được:

1. `QUEUECARE-Foundation-MasterData.postman_collection.json`
2. `QUEUECARE-Identity-RBAC.postman_collection.json`
3. `QUEUECARE-Patient-Profile.postman_collection.json`

Method/path metadata bao phủ các route của 45 controller operations, gồm luồng auth/RBAC, master data, patient profiles, positive và một số negative/IDOR cases. Đây là **có request definition**, không phải bằng chứng request chạy được hay toàn bộ assertion chính xác. `QUEUECARE-Local.postman_environment.json` có variable keys phục vụ URL/token/IDs/test accounts; audit không đọc giá trị.

**Postman verdict:** collection có thể import để review; chưa đủ điều kiện OWNER chạy nghiệm thu với environment chưa được kiểm tra. Cần xác nhận URL trỏ local/test, tài khoản tổng hợp, database cô lập, khả năng cleanup và các request destructive chỉ target dữ liệu test.

## 9. Những quyết định cần OWNER duyệt

1. **Auth lifecycle:** đăng ký có được ACTIVE ngay hay bắt buộc verify email; có cần quên/đặt lại mật khẩu, MFA, failed-login lockout/rate limit không?
2. **RBAC MVP:** giữ hai role USER/ADMIN hay thêm các role nghiệp vụ; ai được quản trị account/patient trong từng Organization/Facility?
3. **Public discovery privacy:** email/phone của Organization/Facility có công khai không; field nào cần public-specific DTO?
4. **Patient model:** account được có nhiều hồ sơ (family/dependants) hay một hồ sơ; ai được tạo hồ sơ cho account khác; quan hệ người thân/đại diện và retention policy?
5. **Master-data scope:** FACILITY ADMIN có được sửa Facility được gán không; được chuyển Department giữa Facility nào; tạo con dưới Organization/Facility inactive có hợp lệ không?
6. **Status semantics:** deactivate Organization/Facility có cascade trạng thái hay chỉ ẩn discovery; reactivation có làm descendants active lại không?
7. **Delete policy:** xác nhận soft-deactivate là hành vi DELETE mong muốn và các resource bị tham chiếu không hard-delete.
8. **Patient list contract:** sort/page allowlist và thứ tự `createdAt` thật cần là ASC hay DESC; cách xử lý sort không hợp lệ.
9. **Audit:** cần giữ security event tới đâu, ai có quyền truy vấn/export audit, có cần before/after field changes không?
10. **Service Catalog:** service code uniqueness scope, category, price/currency/precision, price history, Facility override, Department availability/inheritance, inactive behavior, concurrency/version.
11. **Scheduling/booking:** múi giờ, thời lượng slot, resource/capacity, slot hold expiration, idempotency, cancellation/reschedule/no-show và chống overbooking.
12. **Deposit/payment:** policy tùy Facility, refund eligibility, callback signature/idempotency, payment simulator hay provider tích hợp.
13. **Clinical/queue:** encounter lifecycle, walk-in, Queue state machine, ưu tiên do ai quyết định, waiting-area capacity và return-to-doctor.
14. **Database release:** approve schema ownership/migration/rollback process và PostgreSQL test instance tách biệt; không dùng `ddl-auto=update` làm release strategy.

## 10. Roadmap hoàn thiện toàn bộ API trước OWNER Postman acceptance

| Thứ tự | Giai đoạn và phụ thuộc | API/domain cần hoàn thiện | Gate trước khi qua giai đoạn |
|---:|---|---|---|
| 0 | **Safety & contract closure** — trước mọi test có side effect | Fix PostgreSQL test datasource selection/activation; chốt env local; chốt status/ownership; lỗi tiếng Việt; Facility Admin scope; Patient pageable contract; public PII | Không test nào có thể vô tình trỏ vào database không cô lập; owner decisions được ghi thành contract |
| 1 | **Foundation verification** — không phụ thuộc domain mới | Health/readiness HTTP, error envelope thống nhất, validation/query errors, OpenAPI schema/security, config JWT/DB, API examples | H2 integration và contract checks chạy; startup local không dùng credentials trong source; OpenAPI runtime được xác minh |
| 2 | **Organization/Facility/Department** — đang có source; xử lý gaps trước | Hoàn chỉnh scope, inactive parent/cascade policy, duplicate race/error, sorting, audit/status | CRUD/discovery/status, boundary scope, inactive hierarchy và Postman assertions pass trên DB cô lập |
| 3 | **Identity/Account/RBAC** — nền cho mọi API bảo vệ | Resolve registration/verification, recovery, rate limiting; role/scope catalog; refresh/logout policy; validation Việt hóa | Auth integration, token rotation/revocation, privilege escalation/IDOR và lockout policy được test |
| 4 | **Patient Management** — phụ thuộc Identity | Quyết định patient-account cardinality; staff scoped search; relation/guardian nếu duyệt; status/retention | Owner isolation, admin scope, PII contract, pageable/sort và các luồng tạo/cập nhật pass |
| 5 | **Service Catalog** — phụ thuộc master data + auth scope | Category/service definition, facility offering, department mapping, public list/detail và admin CRUD/status | Owner duyệt data model/pricing/availability; API, persistence constraints, OpenAPI và collection pass |
| 6 | **Doctor & Staff** — phụ thuộc Identity, Organization/Facility/Department, Catalog | Provider/staff profile, specialty/department association, status, scoped management APIs | Mapping staff-account và permissions rõ; không lộ account/private fields trong public DTO |
| 7 | **Schedule/Resource/Availability** — phụ thuộc provider/catalog | Schedule, unavailability, service/resource capacity, slot query/hold | Timezone/capacity/locking/idempotency được chốt; test concurrent slot/overbooking pass |
| 8 | **Appointment & Booking** — phụ thuộc patient, catalog, availability | Create/read/list/confirm/reschedule/cancel, booking state, price/policy snapshot, idempotency | Ownership, slot race, duplicate request, cancellation/reschedule transitions pass |
| 9 | **Deposit/Payment/Refund** — phụ thuộc booking và price snapshot | Deposit policy theo Facility, payment intent/status, simulator/callback, refund request/result | Không mặc định deposit; callback idempotent; refund request khác refund completed; security tests pass |
| 10 | **Check-in & Encounter** — phụ thuộc appointment và patient | Eligibility, QR/booking code, walk-in, check-in, encounter lifecycle | Duplicate check-in, wrong date/status, walk-in và liên kết appointment/encounter pass |
| 11 | **Queue & Waiting Area** — phụ thuộc check-in/encounter/resource | Queue ticket/event/assignment, call/skip/transfer/complete/no-show; waiting area capacity/transfer | State machine hợp lệ, concurrency, không phát số trùng, capacity rule pass |
| 12 | **Clinical Workflow/Diagnostics/Return-to-Doctor** — phụ thuộc encounter, catalog, queue | Service order/task/result/verification; nhiều nhánh patient flow; return visit/ticket | Không nhập nhằng Encounter/Order/Task/Ticket; authorization/audit dữ liệu nhạy cảm pass |
| 13 | **Notification** — phụ thuộc lifecycle events | Preference, notification record, delivery result/retry/simulator | Không gửi lặp ngoài policy; delivery failures quan sát được; payload không rò PII |
| 14 | **Audit & Reporting** — phụ thuộc audit events và module data | Scoped audit query/export nếu duyệt; dashboard counts/wait time/capacity, ETA là estimate | Authorization scope, aggregate đối chiếu dữ liệu nguồn, privacy và pagination pass |
| 15 | **Final API/Postman acceptance** — chỉ sau khi các API được chấp nhận | Migrate/seed test data theo chính sách đã duyệt; chạy toàn bộ integration tests; import/run 3+ collection và collection mới cho module | Mỗi API có assertion status/body/negative auth/validation; test DB riêng; runtime + PostgreSQL + Postman kết quả được ghi lại |

Roadmap này là kế hoạch audit, không phải chấp thuận tự động tạo migration, schema hay endpoint. Mỗi giai đoạn phải có quyết định nghiệp vụ và gate pass trước khi chuyển tiếp.

## 11. Trả lời trực tiếp: đã có thể bắt đầu Postman chưa?

- **Được phép bắt đầu review/import metadata** các collection hiện có.
- **Chưa đủ cơ sở để OWNER nghiệm thu Postman** hoặc chạy collection có ghi dữ liệu: environment target/credentials chưa được xác minh, application chưa được khởi động trong audit này, PostgreSQL chưa được truy cập, và test condition PostgreSQL hiện không khóa datasource bằng `DB_URL`.
- Nếu OWNER muốn kiểm thử API hiện hữu ngay sau khi duyệt, ưu tiên một **local/test database cô lập** và synthetic accounts; trước khi chạy collection mutating, xác nhận base URL và target database bên ngoài audit này. Không dùng production credentials/data.

## 12. Bằng chứng và giới hạn

- Đã kiểm tra production source dưới `src/main/java`, test source dưới `src/test/java`, `build.gradle`, `gradle/wrapper/gradle-wrapper.properties`, `application.properties`, `application-prod.properties`, OpenAPI configuration, ba Postman collection route metadata và các tài liệu API/roadmap có liên quan.
- Không đọc `.env` hay giá trị biến môi trường; không đọc password/token trong Postman environment; không gọi DB; không chạy Gradle, app, browser hoặc Postman.
- 45 operations và test annotation/file totals là số đếm source; OpenAPI status/schema là declarations. Chúng không chứng minh app đang chạy.
- Nội dung này là audit tĩnh để OWNER duyệt scope và thứ tự; các finding về runtime, PostgreSQL và Postman giữ trạng thái **NOT VERIFIED**.
