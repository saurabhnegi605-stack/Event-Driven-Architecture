package com.saurabh.inventoryservice.repository;

import com.saurabh.inventoryservice.domain.InventoryItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InventoryItemRepository extends JpaRepository<InventoryItem, Long> {

    /**
     * Atomically reduces stock only if enough is available.
     * Returns the number of rows updated: 1 = reserved, 0 = unknown SKU or not enough stock.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE InventoryItem i
               SET i.availableQuantity = i.availableQuantity - :qty,
                   i.updatedAt = CURRENT_TIMESTAMP
             WHERE i.sku = :sku
               AND i.availableQuantity >= :qty
            """)
    int reserve(@Param("sku") String sku, @Param("qty") int qty);

    /**
     * Puts stock back. Used to undo earlier items of an order when a later item fails.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE InventoryItem i
               SET i.availableQuantity = i.availableQuantity + :qty,
                   i.updatedAt = CURRENT_TIMESTAMP
             WHERE i.sku = :sku
            """)
    int release(@Param("sku") String sku, @Param("qty") int qty);
}