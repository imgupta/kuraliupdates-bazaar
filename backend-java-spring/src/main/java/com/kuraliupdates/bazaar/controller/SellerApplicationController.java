package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.service.SellerApplicationDirectoryService;
import com.kuraliupdates.bazaar.service.SellerApplicationReadService;
import com.kuraliupdates.bazaar.service.SellerApplicationSubmissionService;
import com.kuraliupdates.bazaar.service.SellerApplicationStatusService;
import com.kuraliupdates.bazaar.service.SellerApplicationCommandService;
import com.kuraliupdates.bazaar.service.SellerApplicationReviewService;
import com.kuraliupdates.bazaar.entity.UserEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;

@RestController
@RequiredArgsConstructor
public class SellerApplicationController {
    private final AuthService authService;
    private final SellerApplicationDirectoryService applicationDirectoryService;
    private final SellerApplicationReadService applicationReadService;
    private final SellerApplicationSubmissionService applicationSubmissionService;
    private final SellerApplicationStatusService applicationStatusService;
    private final SellerApplicationCommandService applicationCommandService;
    private final SellerApplicationReviewService applicationReviewService;


    /** Authenticated seller entry point for the shared CRM/self-service application. */
    @PostMapping("/seller-applications/self")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Created or resumed seller application and continuation token", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerApplicationCommandResult.class)))
    public Map<String, Object> createOrResumeSelf(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Seller application contact/store fields plus application-specific form properties", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerApplicationDetails.class))) @RequestBody Map<String, Object> body) {
        String bearer = authorization != null && authorization.startsWith("Bearer ")
                ? authorization.substring(7).trim() : null;
        UserEntity user = authService.requireUser(bearer);
        if (!"SELLER".equalsIgnoreCase(authService.requireSessionRole(bearer))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "An active seller session is required");
        }
        return applicationCommandService.createOrResumeSelf(user, body);
    }

    @GetMapping("/admin/seller-applications")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Admin seller application queue", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerApplicationDirectoryItem.class))))
    public List<Map<String, Object>> list(@RequestParam(required = false) String search,
                                          @RequestParam(required = false) String status) {
        return applicationDirectoryService.list(search, status);
    }

    @PostMapping("/admin/seller-applications")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Created seller application and continuation token", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerApplicationCommandResult.class)))
    public Map<String, Object> create(@io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Seller application contact/store fields plus application-specific form properties", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerApplicationDetails.class))) @RequestBody Map<String, Object> body, Authentication auth) {
        UserEntity admin = requireAdmin(auth);
        return applicationCommandService.createAdmin(body, admin.getUserId());
    }

    @GetMapping("/admin/seller-applications/{id}")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller application details and current status", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerApplicationView.class)))
    public Map<String,Object> get(@PathVariable String id, Authentication auth) {
        UserEntity admin = requireAdmin(auth);
        return read(id, false);
    }

    @PutMapping("/admin/seller-applications/{id}")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Updated seller application details", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerApplicationView.class)))
    public Map<String, Object> update(@PathVariable String id, @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Seller application contact/store fields plus application-specific form properties", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerApplicationDetails.class))) @RequestBody Map<String, Object> body,
                                      Authentication auth) {
        UserEntity admin = requireAdmin(auth);
        return applicationCommandService.updateAdmin(id, body, admin.getUserId());
    }

    @PutMapping("/seller-applications/{id}")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Updated applicant-owned seller application details", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerApplicationView.class)))
    public Map<String, Object> sellerUpdate(@PathVariable String id,
                                            @RequestHeader("X-Seller-Application-Token") String token,
                                            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Seller application contact/store fields plus application-specific form properties", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerApplicationDetails.class))) @RequestBody Map<String, Object> body) {
        return applicationCommandService.updateApplicant(id, token, body);
    }

    @GetMapping("/seller-applications/{id}")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller application status and current details", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerApplicationView.class)))
    public Map<String,Object> sellerStatus(@PathVariable String id, @RequestHeader("X-Seller-Application-Token") String token) {
        return read(id,true,token);
    }

    @PostMapping(value = "/admin/seller-applications/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Uploaded quarantined seller application document", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerApplicationDocumentUploadResult.class)))
    public Map<String, Object> adminUpload(@PathVariable String id, @RequestParam String documentType,
                                           @RequestParam MultipartFile file, Authentication auth) throws IOException {
        UserEntity admin = requireAdmin(auth);
        return applicationReviewService.upload(id, documentType, file.getOriginalFilename(),
                file.getContentType(), file.getSize(), file.getBytes(), admin.getUserId());
    }

    @PostMapping(value = "/seller-applications/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Uploaded quarantined seller application document", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerApplicationDocumentUploadResult.class)))
    public Map<String, Object> sellerUpload(@PathVariable String id,
            @RequestHeader("X-Seller-Application-Token") String token, @RequestParam String documentType,
            @RequestParam MultipartFile file) throws IOException {
        Map<String, Object> application = read(id, true, token);
        if (Set.of("SUBMITTED", "UNDER_REVIEW", "APPROVED", "REJECTED").contains(String.valueOf(application.get("status"))))
            throw new ApiException(HttpStatus.CONFLICT, "Documents cannot be changed after submission");
        return applicationReviewService.upload(id, documentType, file.getOriginalFilename(),
                file.getContentType(), file.getSize(), file.getBytes(), "SELLER");
    }

    @GetMapping("/admin/seller-applications/{id}/documents")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller application document metadata", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerApplicationDocumentView.class))))
    public List<Map<String, Object>> documents(@PathVariable String id, Authentication auth) {
        UserEntity admin = requireAdmin(auth);
        return applicationReviewService.documents(id);
    }

    @GetMapping("/seller-applications/{id}/documents")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller-visible application document metadata", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerApplicationDocumentView.class))))
    public List<Map<String, Object>> sellerDocuments(@PathVariable String id,
            @RequestHeader("X-Seller-Application-Token") String token) {
        read(id, true, token);
        return applicationReviewService.documents(id);
    }


    @PostMapping("/admin/seller-applications/{id}/submit")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller application submitted for admin review", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerApplicationCommandResult.class)))
    public Map<String,Object> submit(@PathVariable String id,Authentication auth) {
        UserEntity admin = requireAdmin(auth);
        return submitApplication(id,admin.getUserId(),false,null);
    }

    @PostMapping("/seller-applications/{id}/submit")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Seller application submitted for admin review", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerApplicationCommandResult.class)))
    public Map<String,Object> sellerSubmit(@PathVariable String id,
             @RequestHeader("X-Seller-Application-Token") String token,
             @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Seller's explicit agreement acceptance before application submission", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerApplicationAgreement.class))) @RequestBody Map<String,Object> body) {
        read(id,true,token);
        if (body == null || !Boolean.TRUE.equals(body.get("agreementAccepted")))
            throw new ApiException(HttpStatus.BAD_REQUEST,"Seller must personally accept the seller agreement");
        return submitApplication(id,"SELLER",true,token);
    }

    @PatchMapping("/admin/seller-applications/{id}/status")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Updated seller application view", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.SellerApplicationView.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid application status or reason", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authenticated administrator session required", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Administrator role required", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Seller application not found", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Application state prevents this transition", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    public Map<String, Object> status(@PathVariable String id, @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Admin application status and reason", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.SellerApplicationStatusUpdate.class))) @RequestBody Map<String, String> body,
                                      Authentication auth) {
        UserEntity admin = requireAdmin(auth);
        return applicationStatusService.changeStatus(id, body == null ? null : body.get("status"),
                body == null ? null : body.get("reason"), admin.getUserId());
    }

    private Map<String, Object> submitApplication(String id, String actor, boolean sellerAccepted, String token) {
        return applicationSubmissionService.submit(id, actor, sellerAccepted, token);
    }

    private Map<String, Object> read(String id, boolean tokenRequired) {
        return applicationReadService.read(id, tokenRequired, null);
    }

    private Map<String, Object> read(String id, boolean tokenRequired, String token) {
        return applicationReadService.read(id, tokenRequired, token);
    }

    private UserEntity requireAdmin(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()
                || auth.getAuthorities().stream().noneMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Administrator access required");
        }
        if (!(auth.getPrincipal() instanceof UserEntity user)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated administrator identity is unavailable");
        }
        return user;
    }
}