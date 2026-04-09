package com.auction.repository;

import com.auction.model.Auction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface AuctionRepository extends JpaRepository<Auction, Long> {

    List<Auction> findByStatusOrderByCreatedAtDesc(Auction.AuctionStatus status);

    List<Auction> findBySellerId(Long sellerId);

    // Auctions that should become active
    @Query("SELECT a FROM Auction a WHERE a.status = 'PENDING' AND a.startTime <= :now")
    List<Auction> findPendingAuctionsToActivate(LocalDateTime now);

    // Auctions that should end
    @Query("SELECT a FROM Auction a WHERE a.status = 'ACTIVE' AND a.endTime <= :now")
    List<Auction> findActiveAuctionsToEnd(LocalDateTime now);

    @Query("SELECT a FROM Auction a LEFT JOIN FETCH a.seller LEFT JOIN FETCH a.bids WHERE a.id = :id")
    java.util.Optional<Auction> findByIdWithBids(Long id);

    @Query("SELECT a FROM Auction a LEFT JOIN FETCH a.seller ORDER BY a.createdAt DESC")
    List<Auction> findAllWithSeller();
}
