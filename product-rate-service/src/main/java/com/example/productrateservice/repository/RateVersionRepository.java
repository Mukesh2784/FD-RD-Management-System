package com.example.productrateservice.repository;

import com.example.productrateservice.entity.RateVersion;
import com.example.productrateservice.enums.ApprovalStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RateVersionRepository extends JpaRepository<RateVersion, Long> {

    List<RateVersion> findByDepositProduct_Id(Long depositProductId);

    List<RateVersion> findByApprovalStatus(ApprovalStatus approvalStatus);

    boolean existsByDepositProduct_IdAndVersionNumber(Long depositProductId, Integer versionNumber);

    List<RateVersion> findByDepositProduct_IdAndApprovalStatus(Long depositProductId, ApprovalStatus approvalStatus);
}
