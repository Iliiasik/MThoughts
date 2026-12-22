package mt.gametest.client;

import java.util.function.Consumer;

record ClientTestCase(String id, String description, boolean inWorld, Consumer<ClientTestContext> body) {}
