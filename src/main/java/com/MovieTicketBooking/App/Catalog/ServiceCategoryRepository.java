package com.MovieTicketBooking.App.Catalog;

import com.MovieTicketBooking.App.Identity.TenantStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ServiceCategoryRepository extends JpaRepository<ServiceCategory, Short> {

    Optional<ServiceCategory> findByCode(String code);

    @Query("""
        select c from ServiceCategory c
        where exists (select 1 from Offerings o
                      where o.category = c and o.isActive = true and o.tenant.status = :status)
        order by c.name
        """)
    List<ServiceCategory> findWithActiveOfferings(@Param("status") TenantStatus status);
}