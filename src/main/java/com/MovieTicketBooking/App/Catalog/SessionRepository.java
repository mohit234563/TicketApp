package com.MovieTicketBooking.App.Catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SessionRepository extends JpaRepository<Sessions, UUID> {
    Optional<Sessions> findByIdAndTenantId(UUID id, UUID tenantId);
    List<Sessions> findByTenantIdOrderByStartsAtDesc(UUID tenantId);
    List<Sessions> findByTenantIdAndOfferingIdOrderByStartsAtDesc(UUID tenantId, UUID offeringId);
    boolean existsByResource_Layout_Id(UUID layoutId);
    boolean existsByResource_Id(UUID resourceId);

    /**
     * Public search. Empty string means "no filter" for the text parameters
     * (avoids null-parameter typing problems in native queries).
     */
    @Query(nativeQuery = true, value = """
        SELECT se.id
          FROM sessions se
          JOIN offerings o          ON o.id = se.offering_id
          JOIN tenants t            ON t.id = se.tenant_id
          JOIN service_categories c ON c.id = o.category_id
          LEFT JOIN resources r     ON r.id = se.resource_id
          LEFT JOIN venues v        ON v.id = r.venue_id
         WHERE se.status = 'on_sale'
           AND o.is_active = true
           AND t.status = 'active'
           AND se.starts_at > now()
           AND (se.sales_close_at IS NULL OR se.sales_close_at > now())
           AND se.starts_at >= :fromTime
           AND se.starts_at <  :toTime
           AND (:category = '' OR c.code = :category)
           AND (:city = '' OR lower(v.city) = lower(:city))
           AND (:origin = '' OR :destination = '' OR EXISTS (
                 SELECT 1
                   FROM offering_stops a
                   JOIN offering_stops b ON b.offering_id = a.offering_id
                  WHERE a.offering_id = o.id
                    AND lower(a.city) = lower(:origin)
                    AND lower(b.city) = lower(:destination)
                    AND a.is_boarding = true
                    AND b.is_dropping = true
                    AND a.seq < b.seq))
         ORDER BY se.starts_at
         LIMIT 100
        """)
    List<UUID> searchOnSale(@Param("category") String category,
                            @Param("origin") String origin,
                            @Param("destination") String destination,
                            @Param("city") String city,
                            @Param("fromTime") Instant fromTime,
                            @Param("toTime") Instant toTime);
}