# 팜노트 백엔드

팜노트는 약국 영업 담당자가 현장에서 판매·반품·샘플·수금을 한 번에 기록하고, 사무실에서 재고와 거래 내역을 확인하는 서비스입니다. 이 저장소에는 실제 서비스에서 사용한 Kotlin·Spring Boot의 업무별 컨트롤러, 서비스, 저장소, 엔티티가 담겨 있습니다.

## 방문을 마칠 때 어떤 일이 일어나나

1. 영업 담당자가 서명 후 완료를 누르면 [방문 서비스의 finalize](src/main/kotlin/com/pharmacy/backend/visit/service/VisitSessionService.kt)에서 방문 행을 잠급니다. 이미 완료된 방문에 같은 키로 요청하면 앞서 확정한 결과를 반환하고, 다른 키면 충돌을 알립니다.
2. 한 상품을 판매와 샘플로 함께 전달하면 두 수량이 같은 차량 재고를 사용합니다. [재고 조회와 잠금](src/main/kotlin/com/pharmacy/backend/inventory/service/InventoryService.kt)을 거쳐 현재 가용 수량을 확인하고, 합계가 이를 넘으면 완료를 중단합니다. 서명한 수량을 보존해 재고를 보충한 뒤 다시 완료할 수 있게 합니다.
3. [수금과 취소 처리](src/main/kotlin/com/pharmacy/backend/payment/service/PaymentService.kt)에서 create와 reverse를 따라가면 방문 이후의 수금 기록이 어떻게 생성되고 취소되는지 볼 수 있습니다.

## 사무실에서 이어지는 업무

- [수기 거래 작성과 장부 반영](src/main/kotlin/com/pharmacy/backend/sales/service/ManualSalesTransactionService.kt)에서 거래를 작성·검토하고 확정하는 흐름을 볼 수 있습니다.
- [매입 요청 완료 처리](src/main/kotlin/com/pharmacy/backend/purchaserequest/service/PurchaseRequestCompletionService.kt)에서 출고를 완료할 때 요청 품목을 어떻게 처리하는지 확인할 수 있습니다.

이 공개판은 업무 코드 635개를 원래 패키지 구조로 담은 열람용 소스입니다. 독립 실행에는 별도의 인증·설정 모듈, DB 마이그레이션과 빌드 구성이 필요합니다.

[핵심 코드 짧게 보기](https://gist.github.com/ysbc1247/e494c49e991043fb7f98393ea6390ea2)
