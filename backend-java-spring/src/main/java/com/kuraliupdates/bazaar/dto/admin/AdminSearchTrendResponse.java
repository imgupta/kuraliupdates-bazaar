package com.kuraliupdates.bazaar.dto.admin;

public record AdminSearchTrendResponse(
        @io.swagger.v3.oas.annotations.media.Schema(description = "query in the admin search trend response response") String query,
        @io.swagger.v3.oas.annotations.media.Schema(description = "search count in the admin search trend response response") long searchCount) {
}
