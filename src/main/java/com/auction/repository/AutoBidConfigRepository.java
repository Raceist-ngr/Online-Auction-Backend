package com.auction.repository;

import com.auction.model.AutoBidConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AutoBidConfigRepository extends JpaRepository<AutoBidConfig, Long> {

    Optional<AutoBidConfig> findByAuctionIdAndUserId(Long auctionId, Long userId);

    @Query("SELECT a FROM AutoBidConfig a JOIN FETCH a.user WHERE a.auction.id = :auctionId AND a.active = true ORDER BY a.maxAmount DESC")
    List<AutoBidConfig> findActiveConfigsByAuctionId(Long auctionId);
}
