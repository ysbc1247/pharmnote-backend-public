package com.pharmacy.backend.inventory.count.error

import com.pharmacy.backend.inventory.count.dto.InventoryCountVersionConflictDto

class InventoryCountVersionConflictException(
    val conflicts: List<InventoryCountVersionConflictDto>,
) : RuntimeException("Inventory count stock version conflict")
