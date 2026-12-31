package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.controller.BuyerController;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import com.kuraliupdates.bazaar.exception.GlobalExceptionHandler;
import static org.mockito.Mockito.mock;

class CheckoutConfirmationTest {
    @Test
    void onlyCommittedOwnedReferencesForRequestedOperation() throws Exception {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:confirmation;MODE=Oracle;DB_CLOSE_DELAY=-1");
        var db = new JdbcTemplate(ds);
        db.execute("CREATE TABLE ORDERS(ORDER_ID VARCHAR, CHECKOUT_GROUP_ID VARCHAR, BUYER_USER_ID VARCHAR)");
        db.execute("CREATE TABLE BUYER_CHECKOUT_IDEMPOTENCY(BUYER_USER_ID VARCHAR, IDEMPOTENCY_KEY VARCHAR, ORDER_ID VARCHAR, CHECKOUT_GROUP_ID VARCHAR)");
        db.execute("INSERT INTO ORDERS VALUES ('o',null,'a'),('p','g','a'),('q','g','a'),('x',null,'b')");
        db.execute("""
                INSERT INTO BUYER_CHECKOUT_IDEMPOTENCY VALUES ('a','single-1','o',null),
                ('a','basket-1',null,'g'),('a','foreign1','x',null),('a','invalid1','o','g')
                """);
        var orders = new OrderService(null,null,null,db,null,null,null,null,null);
        var controller = new BuyerController(null,orders,null,null,null,mock(E2eRunTagging.class),null);
        var buyer = UserEntity.builder().userId("a").build();
        var auth = new UsernamePasswordAuthenticationToken(buyer,null,List.of(new SimpleGrantedAuthority("ROLE_BUYER")));
        var inactive = new UsernamePasswordAuthenticationToken(buyer,null,List.of(new SimpleGrantedAuthority("ROLE_BUYER")));
        inactive.setAuthenticated(false);
        assertThrows(ApiException.class, () -> controller.checkoutConfirmation("single-1",false,inactive));
        var seller = new UsernamePasswordAuthenticationToken(buyer,null,List.of(new SimpleGrantedAuthority("ROLE_SELLER")));
        assertThrows(ApiException.class, () -> controller.checkoutConfirmation("single-1",false,null));
        assertThrows(ApiException.class, () -> controller.checkoutConfirmation("single-1",false,seller));
        assertTrue(orders.confirmedCheckout(UserEntity.builder().userId("b").build(),"single-1",false).isEmpty());
        for (String key : List.of("absent-1","invalid1","foreign1","basket-1")) {
            var result = controller.checkoutConfirmation(key,false,auth);
            assertEquals(404,result.getStatusCode().value());
            assertNull(result.getBody());
        }
        assertEquals(404,controller.checkoutConfirmation("single-1",true,auth).getStatusCode().value());
        var found = controller.checkoutConfirmation("basket-1",true,auth);
        assertEquals(Map.of("checkoutGroupId","g"),found.getBody());
        assertEquals("no-store",found.getHeaders().getCacheControl());
        assertEquals(Map.of("orderId","o"),controller.checkoutConfirmation("single-1",false,auth).getBody());
        var mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new GlobalExceptionHandler()).build();
        String url = "/buyers/me/checkout-confirmation?grouped=false";
        assertEquals(401,mvc.perform(get(url).header("Idempotency-Key","single-1")).andReturn().getResponse().getStatus());
        assertEquals(403,mvc.perform(get(url).principal(seller).header("Idempotency-Key","single-1")).andReturn().getResponse().getStatus());
        assertEquals(400,mvc.perform(get(url).principal(auth)).andReturn().getResponse().getStatus());
        for (String key : List.of("short","basket-1","foreign1","invalid1")) {
            var miss = mvc.perform(get(url).principal(auth).header("Idempotency-Key",key)).andReturn().getResponse();
            assertEquals(404,miss.getStatus());
            assertEquals("no-store",miss.getHeader("Cache-Control"));
        }
        var ok = mvc.perform(get(url).principal(auth).header("Idempotency-Key","single-1")).andReturn().getResponse();
        assertEquals(200,ok.getStatus());
        assertEquals("no-store",ok.getHeader("Cache-Control"));
        assertEquals("{\"orderId\":\"o\"}",ok.getContentAsString());
        db.execute("INSERT INTO ORDERS VALUES ('bad','g','b')");
        assertEquals(404,controller.checkoutConfirmation("basket-1",true,auth).getStatusCode().value());
        db.execute("ALTER TABLE BUYER_CHECKOUT_IDEMPOTENCY ADD REQUEST_HASH VARCHAR DEFAULT 'prior'");
        var conflict = mvc.perform(post("/buyers/orders").principal(auth).header("Idempotency-Key","single-1")
                .contentType("application/json").content("""
                        {"buyerName":"Fixture","buyerPhone":"9000000000","deliveryAddress":"Fixture","deliveryLocality":"Test",
                        "sellerId":"s","subtotal":1,"finalPayable":1,"paymentMethod":"COD","items":[{"productId":"p","quantity":1}]}
                        """)).andReturn().getResponse();
        assertEquals(409,conflict.getStatus(),conflict.getContentAsString());
        assertTrue(conflict.getContentAsString().contains("\"message\":\"This idempotency key was already used for a different checkout request\""));
        try (var connection = ds.getConnection(); var statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.executeUpdate("INSERT INTO BUYER_CHECKOUT_IDEMPOTENCY VALUES ('a','pending1','o',null,'prior')");
            assertEquals(404,controller.checkoutConfirmation("pending1",false,auth).getStatusCode().value());
            connection.rollback();
        }
    }
}
