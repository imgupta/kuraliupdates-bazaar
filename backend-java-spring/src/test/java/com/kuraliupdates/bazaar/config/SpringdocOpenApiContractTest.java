package com.kuraliupdates.bazaar.config;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Compares the actual Springdoc document with Spring MVC's registered production
 * controller mappings. This catches missing/stale generated API paths without
 * maintaining a second hand-written list of route names.
 */
@SpringBootTest(properties = {
        "server.servlet.context-path=",
        "spring.datasource.url=jdbc:h2:mem:openapi-contract;MODE=Oracle;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.hikari.connection-init-sql=",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=none",
        "springdoc.api-docs.enabled=true",
        "springdoc.swagger-ui.enabled=false",
        "app.jwt.secret=OpenApiContractTestSecretOnlyForTests_ChangeMe_2026"
})
@AutoConfigureMockMvc
class SpringdocOpenApiContractTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private RequestMappingHandlerMapping handlerMapping;

    @Test
    @WithMockUser(roles = "ADMIN")
    void generatedOpenApiContainsEveryRegisteredProductionControllerOperation() throws Exception {
        String document = mockMvc.perform(get("/v3/api-docs").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        Map<String, Object> apiDocument = objectMapper.readValue(document, new TypeReference<>() {});
        @SuppressWarnings("unchecked")
        Map<String, Object> paths = (Map<String, Object>) apiDocument.get("paths");
        Set<String> generated = new TreeSet<>();
        paths.forEach((pathName, operations) -> {
            if (operations instanceof Map<?, ?> operationMap) {
                operationMap.keySet().forEach(method ->
                        generated.add(method.toString().toUpperCase() + " " + pathName));
            }
        });

        Set<String> registered = new TreeSet<>();
        Set<String> missingSuccessResponses = new TreeSet<>();
        Set<String> missingRequestBodySchemas = new TreeSet<>();
        handlerMapping.getHandlerMethods().forEach((mapping, handler) -> {
            if (!isProductionController(handler)) return;
            Set<String> patterns = mapping.getPatternValues();
            Set<String> methods = new LinkedHashSet<>();
            mapping.getMethodsCondition().getMethods().forEach(method -> methods.add(method.name()));
            if (methods.isEmpty()) return;
            boolean requestBodyRequired = java.util.Arrays.stream(handler.getMethodParameters())
                    .anyMatch(parameter -> parameter.hasParameterAnnotation(RequestBody.class));
            for (String pattern : patterns) {
                for (String method : methods) {
                    if (!Set.of("GET", "POST", "PUT", "PATCH", "DELETE").contains(method)) continue;
                    String operationKey = method + " " + pattern;
                    registered.add(operationKey);
                    Object pathItemValue = paths.get(pattern);
                    if (!(pathItemValue instanceof Map<?, ?> pathItem)) continue;
                    Object operationValue = pathItem.get(method.toLowerCase(Locale.ROOT));
                    if (!(operationValue instanceof Map<?, ?> operation)) continue;

                    Object responseValue = operation.get("responses");
                    boolean hasSuccessResponse = responseValue instanceof Map<?, ?> responses
                            && responses.keySet().stream().anyMatch(code -> code.toString().matches("2\\d\\d"));
                    if (!hasSuccessResponse) missingSuccessResponses.add(operationKey);

                    if (requestBodyRequired) {
                        Object bodyValue = operation.get("requestBody");
                        boolean hasBodySchema = bodyValue instanceof Map<?, ?> requestBody
                                && requestBody.get("content") instanceof Map<?, ?> content
                                && content.values().stream().anyMatch(mediaValue ->
                                        mediaValue instanceof Map<?, ?> media && media.containsKey("schema"));
                        if (!hasBodySchema) missingRequestBodySchemas.add(operationKey);
                    }
                }
            }
        });

        Set<String> missing = new TreeSet<>(registered);
        missing.removeAll(generated);
        Set<String> undocumented = new TreeSet<>(generated);
        undocumented.removeAll(registered);

        assertTrue(missing.isEmpty(), () -> "Springdoc is missing registered controller operations: " + missing);
        assertTrue(undocumented.isEmpty(), () -> "Springdoc contains operations without a production controller mapping: " + undocumented);
        assertTrue(missingSuccessResponses.isEmpty(), () -> "Springdoc operations lack a 2xx response declaration: " + missingSuccessResponses);
        assertTrue(missingRequestBodySchemas.isEmpty(), () -> "Springdoc operations with @RequestBody lack a generated request schema: " + missingRequestBodySchemas);
    }

    private boolean isProductionController(HandlerMethod handler) {
        Class<?> type = handler.getBeanType();
        return type.getPackageName().equals("com.kuraliupdates.bazaar.controller")
                && type.isAnnotationPresent(RestController.class);
    }
}
