package com.example.productrateservice.service;

import com.example.productrateservice.dto.RateVersionRequest;
import com.example.productrateservice.dto.RateVersionResponse;
import com.example.productrateservice.entity.DepositProduct;
import com.example.productrateservice.entity.RateVersion;
import com.example.productrateservice.enums.ApprovalStatus;
import com.example.productrateservice.exception.AmbiguousRateException;
import com.example.productrateservice.exception.ApplicableRateNotFoundException;
import com.example.productrateservice.exception.ProductNotFoundException;
import com.example.productrateservice.exception.RateVersionNotFoundException;
import com.example.productrateservice.repository.DepositProductRepository;
import com.example.productrateservice.repository.RateVersionRepository;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@Service
public class RateVersionServiceImpl implements RateVersionService {

    private final RateVersionRepository rateVersionRepository;
    private final DepositProductRepository depositProductRepository;

    public RateVersionServiceImpl(RateVersionRepository rateVersionRepository, DepositProductRepository depositProductRepository){
        this.rateVersionRepository = rateVersionRepository;
        this.depositProductRepository = depositProductRepository;
    }

    @Override
    @Transactional
    @PreAuthorize("hasRole('RATE_MAKER')")
    public RateVersionResponse createDraftRate(RateVersionRequest request) {
        DepositProduct product = depositProductRepository
                .findByProductCode(request.getProductCode())
                .orElseThrow(() -> new ProductNotFoundException(
                        "Product code " + request.getProductCode() + " does not exist"));
        validateRateRequest(request, product);
        List<RateVersion> existingVersions =
                rateVersionRepository.findByDepositProduct_Id(product.getId());
        int nextVersion = existingVersions.stream()
                .map(RateVersion::getVersionNumber)
                .max(Comparator.naturalOrder())
                .orElse(0) + 1;

        RateVersion rateVersion = new RateVersion();

        rateVersion.setDepositProduct(product);
        rateVersion.setCustomerSegment(request.getCustomerSegment());
        rateVersion.setCurrency(request.getCurrency());
        rateVersion.setMinTenureMonths(request.getMinTenureMonths());
        rateVersion.setMaxTenureMonths(request.getMaxTenureMonths());
        rateVersion.setMinAmount(request.getMinAmount());
        rateVersion.setMaxAmount(request.getMaxAmount());
        rateVersion.setAnnualInterestRate(request.getAnnualInterestRate());
        rateVersion.setEffectiveFrom(request.getEffectiveFrom());
        rateVersion.setEffectiveTo(request.getEffectiveTo());
        rateVersion.setVersionNumber(nextVersion);
        rateVersion.setApprovalStatus(ApprovalStatus.DRAFT);
        rateVersion.setCreatedBy(getAuthenticatedUsername());
        RateVersion savedRate = rateVersionRepository.save(rateVersion);
        return mapToResponse(savedRate);
    }

    @Override
    @Transactional(readOnly = true)
    public RateVersionResponse getRateVersionById(Long id) {
        RateVersion rateVersion = findRateVersion(id);
        return mapToResponse(rateVersion);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RateVersionResponse> getRatesByProduct(Long productId) {
        return rateVersionRepository
                .findByDepositProduct_Id(productId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RateVersionResponse> getRatesByStatus(ApprovalStatus approvalStatus) {
        return rateVersionRepository
                .findByApprovalStatus(approvalStatus)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional
    @PreAuthorize("hasRole('RATE_MAKER')")
    public RateVersionResponse submitRateForApproval(Long id) {
        RateVersion rateVersion = findRateVersion(id);
        if (rateVersion.getApprovalStatus() != ApprovalStatus.DRAFT) {
            throw new IllegalArgumentException(
                    "Only DRAFT rates can be submitted for approval");
        }
        String currentUser = getAuthenticatedUsername();
        if (!rateVersion.getCreatedBy().equals(currentUser)) {
            throw new AccessDeniedException(
                    "Only the maker who created this draft can submit it");
        }
        rateVersion.setApprovalStatus(ApprovalStatus.PENDING_APPROVAL);
        RateVersion savedRate = rateVersionRepository.save(rateVersion);
        return mapToResponse(savedRate);
    }


    @Override
    @Transactional
    @PreAuthorize("hasRole('RATE_CHECKER')")
    public RateVersionResponse approveRate(Long id) {
        RateVersion rateVersion = findRateVersion(id);
        if (rateVersion.getApprovalStatus() != ApprovalStatus.PENDING_APPROVAL) {
            throw new IllegalArgumentException(
                    "Only PENDING_APPROVAL rates can be approved");
        }
        String currentUser = getAuthenticatedUsername();
        if (rateVersion.getCreatedBy().equals(currentUser)) {
            throw new AccessDeniedException(
                    "Rate maker cannot approve their own rate");
        }
        validateApprovedRateConflict(rateVersion);
        rateVersion.setApprovalStatus(ApprovalStatus.APPROVED);
        rateVersion.setApprovedBy(currentUser);
        RateVersion savedRate = rateVersionRepository.save(rateVersion);
        return mapToResponse(savedRate);
    }

    @Override
    @Transactional
    @PreAuthorize("hasRole('RATE_CHECKER')")
    public RateVersionResponse rejectRate(Long id) {
        RateVersion rateVersion = findRateVersion(id);
        if (rateVersion.getApprovalStatus() != ApprovalStatus.PENDING_APPROVAL) {
            throw new IllegalArgumentException(
                    "Only PENDING_APPROVAL rates can be rejected");
        }
        String currentUser = getAuthenticatedUsername();
        if (rateVersion.getCreatedBy().equals(currentUser)) {
            throw new AccessDeniedException(
                    "Rate maker cannot reject their own rate");
        }
        rateVersion.setApprovalStatus(ApprovalStatus.REJECTED);
        RateVersion savedRate = rateVersionRepository.save(rateVersion);
        return mapToResponse(savedRate);
    }

    private void validateRateRequest(RateVersionRequest request, DepositProduct product) {
        if (request.getMaxTenureMonths() < request.getMinTenureMonths()) {
            throw new IllegalArgumentException(
                    "Maximum tenure must be greater than or equal to minimum tenure");
        }
        if (request.getMaxAmount().compareTo(request.getMinAmount()) < 0) {
            throw new IllegalArgumentException(
                    "Maximum amount must be greater than or equal to minimum amount");
        }
        if (request.getEffectiveTo() != null
                && request.getEffectiveTo().isBefore(request.getEffectiveFrom())) {

            throw new IllegalArgumentException(
                    "Effective end date cannot be before effective start date");
        }
        if (request.getMinTenureMonths() < product.getMinTenureMonths()
                || request.getMaxTenureMonths() > product.getMaxTenureMonths()) {

            throw new IllegalArgumentException(
                    "Rate tenure must be within product tenure limits");
        }
        if (request.getMinAmount().compareTo(product.getMinDepositAmount()) < 0
                || request.getMaxAmount().compareTo(product.getMaxDepositAmount()) > 0) {

            throw new IllegalArgumentException(
                    "Rate amount must be within product deposit limits");
        }
        if (request.getAnnualInterestRate().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    "Annual interest rate cannot be negative");
        }
    }


    private void validateApprovedRateConflict(RateVersion rateVersion) {
        List<RateVersion> approvedRates = rateVersionRepository.findByApprovalStatus(ApprovalStatus.APPROVED);

        for (RateVersion existingRate : approvedRates) {
            if (!existingRate.getDepositProduct().getId()
                    .equals(rateVersion.getDepositProduct().getId())) {
                continue;
            }
            if (!existingRate.getCustomerSegment()
                    .equals(rateVersion.getCustomerSegment())) {
                continue;
            }
            if (!existingRate.getCurrency()
                    .equals(rateVersion.getCurrency())) {
                continue;
            }
            boolean tenureOverlap =
                    existingRate.getMinTenureMonths() <= rateVersion.getMaxTenureMonths()
                            && existingRate.getMaxTenureMonths() >= rateVersion.getMinTenureMonths();
            boolean amountOverlap =
                    existingRate.getMinAmount().compareTo(rateVersion.getMaxAmount()) <= 0
                            && existingRate.getMaxAmount().compareTo(rateVersion.getMinAmount()) >= 0;
            boolean dateOverlap =
                    datesOverlap(
                            existingRate.getEffectiveFrom(),
                            existingRate.getEffectiveTo(),
                            rateVersion.getEffectiveFrom(),
                            rateVersion.getEffectiveTo()
                    );
            if (tenureOverlap && amountOverlap && dateOverlap) {
                throw new IllegalArgumentException(
                        "An overlapping approved rate already exists for this product");
            }
        }
    }


    private boolean datesOverlap(
            LocalDate start1,
            LocalDate end1,
            LocalDate start2,
            LocalDate end2) {
        boolean firstStartsBeforeSecondEnds =
                end2 == null || !start1.isAfter(end2);
        boolean secondStartsBeforeFirstEnds =
                end1 == null || !start2.isAfter(end1);
        return firstStartsBeforeSecondEnds
                && secondStartsBeforeFirstEnds;
    }

    private RateVersion findRateVersion(Long id) {
        return rateVersionRepository.findById(id)
                .orElseThrow(() -> new RateVersionNotFoundException(
                        "Rate version " + id + " does not exist"));
    }

    private String getAuthenticatedUsername() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new AccessDeniedException(
                    "Authenticated user is required");
        }
        return authentication.getName();
    }

    private RateVersionResponse mapToResponse(RateVersion rateVersion) {
        RateVersionResponse response = new RateVersionResponse();
        response.setId(rateVersion.getId());
        response.setProductCode(rateVersion.getDepositProduct().getProductCode());
        response.setCustomerSegment(rateVersion.getCustomerSegment());
        response.setCurrency(rateVersion.getCurrency());
        response.setMinTenureMonths(rateVersion.getMinTenureMonths());
        response.setMaxTenureMonths(rateVersion.getMaxTenureMonths());
        response.setMinAmount(rateVersion.getMinAmount());
        response.setMaxAmount(rateVersion.getMaxAmount());
        response.setAnnualInterestRate(rateVersion.getAnnualInterestRate());
        response.setEffectiveFrom(rateVersion.getEffectiveFrom());
        response.setEffectiveTo(rateVersion.getEffectiveTo());
        response.setVersionNumber(rateVersion.getVersionNumber());
        response.setApprovalStatus(rateVersion.getApprovalStatus());
        response.setCreatedBy(rateVersion.getCreatedBy());
        response.setApprovedBy(rateVersion.getApprovedBy());
        response.setCreatedAt(rateVersion.getCreatedAt());
        response.setUpdatedAt(rateVersion.getUpdatedAt());

        return response;
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('CUSTOMER', 'RATE_MAKER', 'RATE_CHECKER', 'AUDITOR', 'PRODUCT_ADMIN', 'PRODUCT_ADMINISTRATOR')")
    public RateVersionResponse getApplicableRate(
            String productCode,
            String customerSegment,
            String currency,
            BigDecimal amount,
            Integer tenureMonths,
            LocalDate asOfDate) {
        if (productCode == null || productCode.isBlank()) {
            throw new IllegalArgumentException("Product code is required");
        }
        if (customerSegment == null || customerSegment.isBlank()) {
            throw new IllegalArgumentException("Customer segment is required");
        }
        if (currency == null || !currency.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException(
                    "Currency must be a three-letter uppercase code");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Deposit amount must be greater than zero");
        }
        if (tenureMonths == null || tenureMonths <= 0) {
            throw new IllegalArgumentException(
                    "Tenure must be greater than zero");
        }
        if (asOfDate == null) {
            throw new IllegalArgumentException(
                    "Applicable date is required");
        }
        DepositProduct product = depositProductRepository
                .findByProductCode(productCode)
                .orElseThrow(() -> new ProductNotFoundException(
                        "Product code " + productCode + " does not exist"));
        if (!Boolean.TRUE.equals(product.getActive())) {
            throw new IllegalArgumentException(
                    "Product " + productCode + " is inactive");
        }
        if (amount.compareTo(product.getMinDepositAmount()) < 0
                || amount.compareTo(product.getMaxDepositAmount()) > 0) {

            throw new IllegalArgumentException(
                    "Deposit amount is outside product limits");
        }
        if (tenureMonths < product.getMinTenureMonths()
                || tenureMonths > product.getMaxTenureMonths()) {

            throw new IllegalArgumentException(
                    "Tenure is outside product limits");
        }
        List<RateVersion> approvedRates =
                rateVersionRepository.findByDepositProduct_IdAndApprovalStatus(
                        product.getId(),
                        ApprovalStatus.APPROVED
                );

        List<RateVersion> matchingRates = approvedRates.stream()
                .filter(rate -> rate.getCustomerSegment().equals(customerSegment))
                .filter(rate ->
                        rate.getCurrency().equals(currency))
                .filter(rate -> amount.compareTo(rate.getMinAmount()) >= 0
                                && amount.compareTo(rate.getMaxAmount()) <= 0)
                .filter(rate -> tenureMonths >= rate.getMinTenureMonths()
                                && tenureMonths <= rate.getMaxTenureMonths())
                .filter(rate -> !asOfDate.isBefore(rate.getEffectiveFrom()))
                .filter(rate -> rate.getEffectiveTo() == null
                                || !asOfDate.isAfter(rate.getEffectiveTo()))
                .toList();
        if (matchingRates.isEmpty()) {
            throw new ApplicableRateNotFoundException(
                    "No approved applicable rate found for product "
                            + productCode);
        }
        if (matchingRates.size() > 1) {
            throw new AmbiguousRateException(
                    "Multiple approved rates match product "
                            + productCode);
        }
        return mapToResponse(matchingRates.get(0));
    }
}