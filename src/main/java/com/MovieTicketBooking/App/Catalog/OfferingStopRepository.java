package com.MovieTicketBooking.App.Catalog;

import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;


public interface OfferingStopRepository extends JpaRepository<OfferingStop, UUID> {

   List<OfferingStop> findByOfferingIdOrderBySeq(UUID offeringId);

   @Modifying
   @Transactional
   void deleteByOfferingId(UUID offeringId);
}