# Fresh Oracle schema bootstrap

PR #523 restores a non-destructive foundation for an empty Oracle schema.

## Source and scope

The historical migration-removal commit `1c43319281573d23f1b22e1bc97f64ae5548e292` contains the deleted V5–V10 DDL. The fresh V1 migration reconstructs the table creation portion of V5 and the required V6–V10 definitions. It excludes the V5 DROP block, V12 address backfill and V13 staging reset. Existing V14+ migrations remain unchanged.

## Foundation tables

- Identity: USERS, USER_ADDRESSES, AUTH_OTPS, USER_SESSIONS.
- Marketplace: SELLERS, PRODUCTS, BILL_DISCOUNTS, COUPONS.
- Orders and delivery: ORDERS, ORDER_ITEMS, DELIVERY_AGENTS.
- Negotiation: NEGOTIATION_CHATS, CHAT_MESSAGES.
- Search: SEARCH_TRENDS.
- Daily Help: DAILY_HELP_SERVICES, DAILY_HELP_PROFESSIONALS, DAILY_HELP_BOOKINGS, DAILY_HELP_PROFESSIONAL_SLOTS.

The Daily Help catalogue seed is retained; no buyer, seller, order or historical operational data is seeded. Later Flyway migrations remain responsible for current columns, constraints, configuration and audit tables.

## Release gate

Run the complete Flyway chain on a genuinely empty Oracle application schema. Verify Hibernate schema validation, authentication, onboarding, catalogue, checkout, delivery and Daily Help before deployment. A failed V14 history row must not be treated as proof of a successful fresh migration. Do not run this baseline manually against a populated schema.
