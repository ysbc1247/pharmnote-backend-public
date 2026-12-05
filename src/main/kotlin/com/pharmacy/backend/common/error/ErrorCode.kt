package com.pharmacy.backend.common.error

import org.springframework.http.HttpStatus

enum class ErrorCode(
    val status: HttpStatus,
    val code: String,
    val message: String,
    val retryable: Boolean = false,
) {
    VALIDATION_FAILED(
        HttpStatus.BAD_REQUEST,
        "COMMON-001",
        "입력값을 확인해 주세요.",
    ),
    PRODUCT_BASE_UNIT_IMMUTABLE(
        HttpStatus.BAD_REQUEST, "PRD-020", "최소 재고단위는 제품 생성 후 변경할 수 없습니다. 제품의 기존 단위를 사용해 주세요.",
    ),
    AUDIT_QUERY_INVALID(
        HttpStatus.BAD_REQUEST, "AUD-001",
        "감사 기록은 최대 90일, 한 번에 100건까지 조회할 수 있습니다. 기간과 다음 페이지 정보를 확인해 주세요.",
    ),
    MALFORMED_REQUEST(
        HttpStatus.BAD_REQUEST,
        "COMMON-002",
        "요청 형식이 올바르지 않습니다.",
    ),
    UNSUPPORTED_MEDIA_TYPE(
        HttpStatus.UNSUPPORTED_MEDIA_TYPE,
        "COMMON-005",
        "지원하지 않는 요청 형식입니다.",
    ),
    UNSUPPORTED_METHOD(
        HttpStatus.METHOD_NOT_ALLOWED,
        "COMMON-006",
        "지원하지 않는 요청 방식입니다.",
    ),
    TENANT_REQUIRED(
        HttpStatus.BAD_REQUEST,
        "TNT-001",
        "접속할 테넌트를 확인할 수 없습니다.",
    ),
    TENANT_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "TNT-002",
        "활성 테넌트를 찾을 수 없습니다.",
    ),
    AUTHENTICATION_REQUIRED(
        HttpStatus.UNAUTHORIZED,
        "AUTH-001",
        "로그인이 필요합니다.",
    ),
    INVALID_CREDENTIALS(
        HttpStatus.UNAUTHORIZED,
        "AUTH-002",
        "로그인 정보가 올바르지 않습니다.",
    ),
    ACCOUNT_LOCKED(
        HttpStatus.LOCKED,
        "AUTH-003",
        "로그인 시도가 제한되었습니다. 잠시 후 다시 시도해 주세요.",
    ),
    ACCESS_DENIED(
        HttpStatus.FORBIDDEN,
        "AUTH-004",
        "이 작업을 수행할 권한이 없습니다.",
    ),
    INVALID_ACCESS_TOKEN(
        HttpStatus.UNAUTHORIZED,
        "AUTH-005",
        "인증 토큰이 유효하지 않습니다.",
    ),
    INVALID_REFRESH_TOKEN(
        HttpStatus.UNAUTHORIZED,
        "AUTH-006",
        "세션을 갱신할 수 없습니다. 다시 로그인해 주세요.",
    ),
    EXPIRED_REFRESH_TOKEN(
        HttpStatus.UNAUTHORIZED,
        "AUTH-007",
        "세션이 만료되었습니다. 다시 로그인해 주세요.",
    ),
    REUSED_REFRESH_TOKEN(
        HttpStatus.UNAUTHORIZED,
        "AUTH-008",
        "재사용된 세션 토큰이 감지되어 로그아웃되었습니다.",
    ),
    PROTOTYPE_ADMIN_SHORTCUT_UNAVAILABLE(
        HttpStatus.NOT_FOUND,
        "AUTH-009",
        "관리자 빠른 로그인을 사용할 수 없습니다.",
    ),
    PROTOTYPE_ADMIN_SHORTCUT_RATE_LIMITED(
        HttpStatus.TOO_MANY_REQUESTS,
        "AUTH-010",
        "빠른 로그인 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.",
        retryable = true,
    ),
    ACTIVATION_RATE_LIMITED(
        HttpStatus.TOO_MANY_REQUESTS,
        "AUTH-011",
        "활성화 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.",
        retryable = true,
    ),
    ACTIVATION_PASSWORD_WEAK(
        HttpStatus.BAD_REQUEST,
        "AUTH-012",
        "비밀번호 보안 조건을 모두 충족해 주세요.",
    ),
    ACTIVATION_PASSWORD_MISMATCH(
        HttpStatus.BAD_REQUEST,
        "AUTH-013",
        "비밀번호 확인이 일치하지 않습니다.",
    ),
    INVITATION_DELIVERY_RATE_LIMITED(
        HttpStatus.TOO_MANY_REQUESTS,
        "AUTH-014",
        "초대 메일 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.",
        retryable = true,
    ),
    PUBLIC_INQUIRY_RATE_LIMITED(
        HttpStatus.TOO_MANY_REQUESTS,
        "MKT-001",
        "문의 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.",
        retryable = true,
    ),
    RESOURCE_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "COMMON-003",
        "요청한 리소스를 찾을 수 없습니다.",
    ),
    CONFLICT(
        HttpStatus.CONFLICT,
        "COMMON-004",
        "현재 상태에서는 요청을 처리할 수 없습니다.",
    ),
    PRODUCT_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "PRD-001",
        "상품을 찾을 수 없습니다.",
    ),
    PRODUCT_VARIANT_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "PRD-002",
        "상품 규격을 찾을 수 없습니다.",
    ),
    PACK_UNIT_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "PRD-003",
        "포장 단위를 찾을 수 없습니다.",
    ),
    PRODUCT_FAMILY_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "PRODUCT_FAMILY_NOT_FOUND",
        "제품군을 찾을 수 없습니다.",
    ),
    PRODUCT_FAMILY_TENANT_MISMATCH(
        HttpStatus.BAD_REQUEST,
        "PRODUCT_FAMILY_TENANT_MISMATCH",
        "같은 회사의 제품만 제품군에 연결할 수 있습니다.",
    ),
    PRODUCT_FAMILY_MIN_ACTIVE_PRODUCTS_REQUIRED(
        HttpStatus.BAD_REQUEST,
        "MIN_ACTIVE_PRODUCTS_REQUIRED",
        "제품군을 사용하려면 사용 중인 하위 제품을 2개 이상 연결해 주세요.",
    ),
    PRODUCT_FAMILY_CODE_DUPLICATE(
        HttpStatus.CONFLICT,
        "CODE_DUPLICATE",
        "이미 사용 중인 제품군 코드입니다.",
    ),
    PRODUCT_FAMILY_INACTIVE(
        HttpStatus.CONFLICT,
        "INACTIVE",
        "이미 사용 중지된 제품군입니다.",
    ),
    ACCOUNT_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "ACC-001",
        "약국을 찾을 수 없습니다.",
    ),
    ACCOUNT_PRODUCT_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "ACC-002",
        "약국 상품 설정을 찾을 수 없습니다.",
    ),
    INITIAL_RECEIVABLE_ALREADY_REGISTERED(
        HttpStatus.CONFLICT,
        "INITIAL_RECEIVABLE_ALREADY_REGISTERED",
        "초기 미수금이 이미 등록되어 있습니다.",
    ),
    INITIAL_RECEIVABLE_OPERATIONAL_LEDGER_EXISTS(
        HttpStatus.CONFLICT,
        "INITIAL_RECEIVABLE_OPERATIONAL_LEDGER_EXISTS",
        "판매, 수금 또는 반품 내역이 있어 초기 미수금을 등록할 수 없습니다.",
    ),
    INITIAL_RECEIVABLE_AMOUNT_INVALID(
        HttpStatus.BAD_REQUEST,
        "INITIAL_RECEIVABLE_AMOUNT_INVALID",
        "초기 미수금은 1원 이상의 정수로 입력해 주세요.",
    ),
    INITIAL_RECEIVABLE_DATE_NOT_ALLOWED(
        HttpStatus.BAD_REQUEST,
        "INITIAL_RECEIVABLE_DATE_NOT_ALLOWED",
        "기준일은 오늘 이후로 지정할 수 없습니다.",
    ),
    INITIAL_RECEIVABLE_PERMISSION_DENIED(
        HttpStatus.FORBIDDEN,
        "INITIAL_RECEIVABLE_PERMISSION_DENIED",
        "초기 미수금을 등록할 권한이 없습니다.",
    ),
    RECEIVABLE_VERSION_CONFLICT(
        HttpStatus.CONFLICT,
        "RECEIVABLE_VERSION_CONFLICT",
        "미수금이 다른 곳에서 변경되었습니다. 최신 정보를 불러온 뒤 다시 시도해 주세요.",
    ),
    ACCOUNT_SCOPE_FORBIDDEN(
        HttpStatus.FORBIDDEN,
        "ACCOUNT_SCOPE_FORBIDDEN",
        "현재 담당하는 약국만 조회하거나 변경할 수 있습니다.",
    ),
    IDEMPOTENCY_KEY_CONFLICT(
        HttpStatus.CONFLICT,
        "IDEMPOTENCY_KEY_CONFLICT",
        "동일한 요청 키가 다른 초기 미수금 요청에 사용되었습니다.",
    ),
    ACCOUNT_TRANSFER_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "ACC-003",
        "담당자 이관 내역을 찾을 수 없습니다.",
    ),
    SALES_REP_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "USR-001",
        "영업 담당자를 찾을 수 없습니다.",
    ),
    TRADE_STATEMENT_PARTY_INVALID(
        HttpStatus.BAD_REQUEST,
        "TRADE_STATEMENT_PARTY_INVALID",
        "거래명세서 당사자 정보가 올바르지 않습니다.",
    ),
    SUPPLIER_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "SUP-001",
        "공급사를 찾을 수 없습니다.",
    ),
    SUPPLIER_PRODUCT_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "SUP-002",
        "공급사 상품을 찾을 수 없습니다.",
    ),
    PRICE_EFFECTIVE_PERIOD_CONFLICT(
        HttpStatus.CONFLICT,
        "PRC-001",
        "가격 적용 기간이 기존 이력과 겹칩니다.",
    ),
    STOCK_LOCATION_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "INV-001",
        "재고 위치를 찾을 수 없습니다.",
    ),
    STOCK_BALANCE_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "INV-002",
        "재고 잔액을 찾을 수 없습니다.",
    ),
    INSUFFICIENT_STOCK(
        HttpStatus.CONFLICT,
        "INV-003",
        "사용 가능한 재고가 부족합니다.",
    ),
    INVALID_INVENTORY_MOVEMENT(
        HttpStatus.BAD_REQUEST,
        "INV-004",
        "재고 이동 정보가 올바르지 않습니다.",
    ),
    INVENTORY_COUNT_VERSION_CONFLICT(
        HttpStatus.CONFLICT,
        "INV-005",
        "재고가 다른 곳에서 변경되었습니다. 최신 수량을 확인해 주세요.",
    ),
    INVENTORY_COUNT_BATCH_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "INV-006",
        "재고 실사 이력을 찾을 수 없습니다.",
    ),
    INVENTORY_COUNT_INVALID(
        HttpStatus.BAD_REQUEST,
        "INV-007",
        "재고 실사 요청을 확인해 주세요.",
    ),
    CATALOG_DELETE_VERSION_CONFLICT(
        HttpStatus.CONFLICT, "CATALOG_DELETE_VERSION_CONFLICT", "제품 정보가 변경되었습니다. 삭제 가능 여부를 다시 확인해 주세요.",
    ),
    CATALOG_DELETE_BLOCKED(
        HttpStatus.CONFLICT, "CATALOG_DELETE_BLOCKED", "사용 내역 또는 제품 구성 조건으로 삭제할 수 없습니다. 최신 삭제 가능 여부를 확인해 주세요.",
    ),
    INVENTORY_COUNT_VARIANT_INACTIVE(
        HttpStatus.CONFLICT,
        "INV-011",
        "사용중지된 종류/사이즈가 포함되어 있습니다. 입력 내용을 다시 확인해 주세요.",
    ),
    PAYMENT_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "PAY-001",
        "수금 내역을 찾을 수 없습니다.",
    ),
    OPERATION_ALREADY_REVERSED(
        HttpStatus.CONFLICT,
        "TXN-001",
        "이미 취소된 거래입니다.",
    ),
    INVALID_TRANSACTION_STATE(
        HttpStatus.CONFLICT,
        "TXN-002",
        "현재 거래 상태에서는 요청을 처리할 수 없습니다.",
    ),
    IDEMPOTENCY_CONFLICT(
        HttpStatus.CONFLICT,
        "TXN-003",
        "동일한 요청 키가 다른 작업에 사용되었습니다.",
    ),
    SALES_TRANSACTION_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "SAL-001",
        "판매 거래를 찾을 수 없습니다.",
    ),
    RETURN_INSPECTION_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "RTN-001",
        "반품 검사 내역을 찾을 수 없습니다.",
    ),
    PURCHASE_TRANSACTION_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "PUR-001",
        "매입 거래를 찾을 수 없습니다.",
    ),
    PURCHASE_REQUEST_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "PREQ-001",
        "매입 요청을 찾을 수 없습니다.",
    ),
    PURCHASE_REQUEST_LINE_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "PREQ-002",
        "매입 요청 품목을 찾을 수 없습니다.",
    ),
    PURCHASE_REQUEST_VERSION_CONFLICT(
        HttpStatus.CONFLICT,
        "PREQ-003",
        "요청이 다른 곳에서 변경되었습니다. 새로고침 후 다시 시도해 주세요.",
    ),
    PURCHASE_REQUEST_PRICE_NOT_AVAILABLE(
        HttpStatus.CONFLICT,
        "PREQ-004",
        "현재 적용할 수 있는 공급가가 없습니다.",
    ),
    PURCHASE_REQUEST_OWNER_PRICE_REQUIRED(
        HttpStatus.FORBIDDEN,
        "PREQ-005",
        "매입단가는 담당자만 수정할 수 있습니다. 요청을 반송한 뒤 담당자가 수정하여 다시 제출해 주세요.",
    ),
    SUPPLIER_PAYABLE_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "SPAY-001",
        "공급사 미지급금 계정을 찾을 수 없습니다.",
    ),
    SUPPLIER_PAYABLE_VERSION_CONFLICT(
        HttpStatus.CONFLICT,
        "SPAY-002",
        "담당자 미수금이 다른 곳에서 변경되었습니다. 최신 내역을 불러온 뒤 다시 시도해 주세요.",
    ),
    SUPPLIER_PAYABLE_INACTIVE(
        HttpStatus.CONFLICT,
        "SPAY-003",
        "비활성 담당자 정산계정에는 수금을 등록할 수 없습니다.",
    ),
    SUPPLIER_PAYABLE_OPENING_BALANCE_EXISTS(
        HttpStatus.CONFLICT,
        "SPAY-004",
        "이 담당자의 유효한 초기미수금이 이미 등록되어 있습니다.",
    ),
    PURCHASE_STATEMENT_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "PSTM-001",
        "매입 거래명세서를 찾을 수 없습니다.",
    ),
    INTERNAL_SUPPLY_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "SUPPLY-001",
        "내부 공급 거래를 찾을 수 없습니다.",
    ),
    INTERNAL_SUPPLY_VERSION_CONFLICT(
        HttpStatus.CONFLICT,
        "SUPPLY-002",
        "내부 출고 요청이 다른 곳에서 변경되었습니다. 최신 정보를 불러온 뒤 다시 시도해 주세요.",
    ),
    INTERNAL_SUPPLY_POLICY_NOT_CONFIGURED(
        HttpStatus.CONFLICT,
        "SUPPLY-003",
        "중앙창고 출고 정책을 확인할 수 없습니다. 관리자에게 문의해 주세요.",
    ),
    INTERNAL_SUPPLY_NEGATIVE_CONFIRMATION_REQUIRED(
        HttpStatus.CONFLICT,
        "SUPPLY-004",
        "중앙창고 재고가 부족합니다. 사유와 확인을 입력한 뒤 다시 시도해 주세요.",
    ),
    INTERNAL_SUPPLY_PRICE_REASON_REQUIRED(
        HttpStatus.BAD_REQUEST,
        "SUPPLY-005",
        "제안 출고가를 변경한 사유를 입력해 주세요.",
    ),
    VISIT_SCHEDULE_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "VSC-001",
        "방문 일정을 찾을 수 없습니다.",
    ),
    VISIT_SESSION_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "VST-001",
        "방문 작업을 찾을 수 없습니다.",
    ),
    VISIT_VEHICLE_CHECK_REQUIRED(
        HttpStatus.CONFLICT, "VST-004", "차량 확인 기록이 없거나 수량이 변경되었습니다. 차량확인 단계에서 수량을 확인하고 Cart로 이동한 뒤 다시 서명해 주세요.",
    ),
    VISIT_PRICE_SNAPSHOT_REQUIRED(
        HttpStatus.CONFLICT, "VST-003", "추천 단가 정보를 다시 확인한 후 약국 확인을 진행해 주세요.",
    ),
    SALE_PRICE_NOT_AVAILABLE(
        HttpStatus.CONFLICT, "SAL-010", "적용 가능한 판매 단가가 없습니다. 제품 단가를 확인해 주세요.",
    ),
    VISIT_VARIANT_INACTIVE(
        HttpStatus.CONFLICT, "VST-005", "사용중지된 종류/사이즈가 포함되어 있습니다. 입력 내용을 다시 확인해 주세요.",
    ),
    VISIT_DRAFT_VERSION_CONFLICT(
        HttpStatus.CONFLICT,
        "VST-002",
        "현재 상태에서는 요청을 처리할 수 없습니다.",
    ),
    ORDER_REQUEST_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "ORD-001",
        "주문 요청을 찾을 수 없습니다.",
    ),
    COURIER_REQUEST_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "CRH-001",
        "택배 요청을 찾을 수 없습니다.",
    ),
    COURIER_PRICE_PROVENANCE_REQUIRED(
        HttpStatus.CONFLICT,
        "CRH-002",
        "판매 단가의 기준 정보를 확인할 수 없습니다. 담당자가 최신 권장가를 확인하고 요청을 다시 제출해 주세요.",
    ),
    COURIER_SHIPPING_FEE_REQUIRED(
        HttpStatus.BAD_REQUEST, "CRH-003", "택배비를 0원 이상 999999999999원 이하 정수로 직접 입력해 주세요. 화면을 최신 버전으로 업데이트한 뒤 다시 시도해 주세요.",
    ),
    INVENTORY_OPENING_NOT_ELIGIBLE(
        HttpStatus.CONFLICT, "INV-010", "이미 재고 또는 거래·실사 이력이 있는 제품은 초기재고를 등록할 수 없습니다. 최신 재고를 확인해 주세요.",
    ),
    COURIER_REQUEST_LINE_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "CRD-001",
        "택배 요청 품목을 찾을 수 없습니다.",
    ),
    INTERNAL_ERROR(
        HttpStatus.INTERNAL_SERVER_ERROR,
        "COMMON-999",
        "요청을 처리하는 중 오류가 발생했습니다.",
        retryable = true,
    ),
}
