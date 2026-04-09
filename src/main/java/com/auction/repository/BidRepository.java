package com.auction.repository;

import com.auction.model.Bid;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BidRepository extends JpaRepository<Bid, Long> {

    List<Bid> findByAuctionIdOrderByAmountDesc(Long auctionId);

    List<Bid> findByAuctionIdOrderByTimestampDesc(Long auctionId);

    Optional<Bid> findTopByAuctionIdOrderByAmountDesc(Long auctionId);

    @Query("SELECT b FROM Bid b WHERE b.auction.id = :auctionId AND b.bidder.id = :userId ORDER BY b.amount DESC")
    List<Bid> findByAuctionIdAndBidderIdOrderByAmountDesc(Long auctionId, Long userId);

    @Query("SELECT b FROM Bid b JOIN FETCH b.bidder WHERE b.auction.id = :auctionId ORDER BY b.timestamp DESC")
    List<Bid> findByAuctionIdWithBidder(Long auctionId);

    long countByAuctionId(Long auctionId);
}
