package dev.kolombetm.payflow.user.admin;

import dev.kolombetm.payflow.common.PageResponse;
import dev.kolombetm.payflow.limits.*;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.Currency;
import java.util.UUID;

@RestController
@RequestMapping("/admin/limits")
public class AdminLimitsController {
    private final LimitsService limitsService;

    public AdminLimitsController(LimitsService limitsService) {
        this.limitsService = limitsService;
    }

    @GetMapping("/{currency}")
    public CurrencyLimitResponse getLimit(@PathVariable("currency") Currency currency) {
        return CurrencyLimitResponse.from(limitsService.getCurrencyLimit(currency));
    }

    @PutMapping("/{currency}")
    public CurrencyLimitResponse updateCurrencyLimit(@PathVariable("currency") Currency currency, @Valid @RequestBody UpdateLimitRequest updateLimitRequest, @AuthenticationPrincipal Jwt jwt) {
        UUID adminId = UUID.fromString(jwt.getSubject());
        return CurrencyLimitResponse.from(limitsService.updateCurrencyLimit(currency, updateLimitRequest, adminId));
    }

    @GetMapping("/{currency}/history")
    public PageResponse<CurrencyLimitChangeResponse> getHistory(@PathVariable("currency") Currency currency, @PageableDefault(size = 20, sort = "changedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Page<CurrencyLimitChange> currencyLimits = limitsService.getHistory(currency, pageable);
        return PageResponse.from(currencyLimits.map(CurrencyLimitChangeResponse::from));
    }
}
