package com.MovieTicketBooking.App.Catalog;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "ticket_types")
@Getter@Setter@NoArgsConstructor
public class TicketTypes {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "session_id",nullable = false)
    private Sessions session;
    @Column(nullable = false)
    private String name;
    private String section;
    @Column(nullable = false,name = "base_price")
    private long basePrice;
    @Column(nullable = false,name = "tax_bps")
    private int taxBPS;
    private Integer capacity;
    @Column(name = "sold_count",nullable = false)
    private int soldCount=0;
    @Column(name = "held_count",nullable = false)
    private int heldCount=0;
    @Column(name = "max_per_booking",nullable = false)
    private int maxPerBooking=10;
}
