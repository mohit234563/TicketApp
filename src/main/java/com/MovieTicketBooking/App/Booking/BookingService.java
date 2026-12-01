package com.MovieTicketBooking.App.Booking;


import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.MovieTicketBooking.App.Booking.BookingDtos.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;

@Service
@RequiredArgsConstructor
public class BookingService {
    private static final int HOLD_MINUTES = 10;
    private static final int MAX_SEATS = 6;
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no 0/O/1/I
    private static final SecureRandom RANDOM = new SecureRandom();

    private final NamedParameterJdbcTemplate jdbc;


    @Transactional
    public BookingResponse hold(UUID customerId,HoldRequest req,String IdempotencyKey){
        if(IdempotencyKey!=null && !IdempotencyKey.isBlank()){
            List<UUID>existing=jdbc.queryForList(
                    "SELECT id FROM bookings WHERE idempotency_key=:k AND customer_id=:c",
                    new MapSqlParameterSource("k",IdempotencyKey).addValue("c",customerId),
                    UUID.class
            );
            if(!existing.isEmpty())return get(customerId,existing.get(0));
        }else{
            IdempotencyKey=null;
        }
        Set<UUID>seats=new LinkedHashSet<>(req.seatIds());
        if(seats.size()>MAX_SEATS){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"You can only book"+MAX_SEATS+"at once.");
        }
        List<UUID>tenants=jdbc.queryForList(
                "SELECT tenant_id FROM sessions WHERE id=:id AND status::text='on_sale' AND starts_at>now()",
                new MapSqlParameterSource("id",req.sessionId()),UUID.class
        );
        if (tenants.isEmpty()){
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Session Not available.");
        }
        UUID bookingId=UUID.randomUUID();
        OffsetDateTime expiresAt=OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(HOLD_MINUTES);

        jdbc.update("""
                        INSERT INTO bookings (id,reference,tenant_id,customer_id,session_id,channel,idempotency_key,expires_at)
                        VALUES(:id,:ref,:tenant,:customId,:sessionId,'web',:idemKey,:expiresAt)
                        """,
                new MapSqlParameterSource("id",bookingId)
                        .addValue("ref",newReference())
                        .addValue("tenant",tenants.get(0))
                        .addValue("customId",customerId)
                        .addValue("sessionId",req.sessionId())
                        .addValue("idemKey",IdempotencyKey)
                        .addValue("expiresAt",expiresAt));
        int claimed=jdbc.update("""
                UPDATE session_seats
                SET status='held',held_by_booking=:b,hold_expires_at=:exp
                WHERE session_id=:sess
                AND seat_id IN(:seats)
                AND (status='available' OR (status='held' AND hold_expires_at<now()))           
                """,
                new MapSqlParameterSource("b",bookingId)
                        .addValue("exp",expiresAt)
                        .addValue("sess",req.sessionId())
                        .addValue("seats",seats));
        if(claimed!= seats.size()){
            throw new ResponseStatusException(HttpStatus.CONFLICT,"One or more seats are no longer available");
        }
        Long subTotal=jdbc.queryForObject(
                "SELECT COALESCE(SUM(price),0) FROM session_seats WHERE held_by_booking=:id",
                new MapSqlParameterSource("id",bookingId),
                Long.class);

        jdbc.update("UPDATE bookings SET subtotal=:s,total_amount=:s WHERE id=:id",
                new MapSqlParameterSource("s",subTotal)
                        .addValue("id",bookingId));
        return get(customerId,bookingId);
    }

    @Transactional(readOnly = true)
    public BookingResponse get(UUID customerID,UUID bookingId){
        List<BookingResponse>rows=jdbc.query("""
                select id,reference,status::text AS status,session_id,subtotal,total_amount,expires_at
                FROM bookings where id=:id AND customer_id=:c
                """,new MapSqlParameterSource("id",bookingId).addValue("c",customerID),
                (rs,i)->new BookingResponse(
                        rs.getObject("id",UUID.class),
                        rs.getString("reference"),
                        rs.getString("status"),
                        List.of(),
                        rs.getObject("session_id", UUID.class),
                        rs.getLong("subtotal"),
                        rs.getLong("total_amount"),
                        rs.getObject("expires_at", OffsetDateTime.class)));
        if(rows.isEmpty()){
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Booking not found");
        }
        List<UUID>seats=jdbc.queryForList(
                "SELECT seat_id FROM session_seats where held_by_booking=:id ORDER BY seat_id",
                new MapSqlParameterSource("id",bookingId), UUID.class);
        BookingResponse b=rows.get(0);
        return new BookingResponse(b.id(), b.reference(), b.status(), seats, b.sessionId(), b.subTotal(), b.totalAmount(), b.expireAt());
    }


    @Scheduled(fixedDelay = 60_000)
    @Transactional
    public void expirePending(){
        jdbc.getJdbcTemplate().update(
                "UPDATE bookings SET status='expired' WHERE status='pending' AND expires_at<now()"
        );
    }


    private String newReference(){
        StringBuilder sb=new StringBuilder("TKT-");
        for(int i=0;i<8;i++){
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
