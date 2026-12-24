package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.service.SearchAnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/analytics")
@RequiredArgsConstructor
public class SearchAnalyticsController {

    private final SearchAnalyticsService searchAnalyticsService;

    @PostMapping("/search")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "202", description = "Search event accepted", content = @io.swagger.v3.oas.annotations.media.Content())
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Search query was not accepted", content = @io.swagger.v3.oas.annotations.media.Content())
    public ResponseEntity<Void> recordSearch(@RequestBody SearchEventRequest request,
                                             Authentication authentication,
                                             HttpServletRequest servletRequest) {
        boolean recorded = searchAnalyticsService.recordSearch(
                request == null ? null : request.query(), authentication,
                servletRequest == null ? null : servletRequest.getRemoteAddr());
        return recorded ? ResponseEntity.accepted().build() : ResponseEntity.badRequest().build();
    }

    public record SearchEventRequest(String query, String userId) {
    }
}
