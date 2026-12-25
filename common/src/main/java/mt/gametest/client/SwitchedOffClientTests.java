package mt.gametest.client;

import mt.client.MTClient;
import mt.client.repository.SlideRepository;

import java.util.Map;

final class SwitchedOffClientTests {
    private static final int REACTION_TIMEOUT = 40;
    private static final int LISTENING = 60;

    private SwitchedOffClientTests() {}

    private static boolean slidesLoaded() {
        Object repository = Internals.read(MTClient.class, null, "slideRepository");
        return !((Map<?, ?>) Internals.read(SlideRepository.class, repository, "slideCache")).isEmpty();
    }

    static void slides(ClientTestContext test) {
        test.waitFor("the slides to load with the overlay on", REACTION_TIMEOUT, SwitchedOffClientTests::slidesLoaded);
        test.config(config -> config.getSleepOverlay().enabled = false);
        test.waitFor("the slides to leave the memory", REACTION_TIMEOUT, () -> !slidesLoaded());
        test.check("a resource reload should not load slides while the overlay is off", () -> {
            MTClient.reloadSlides(test.minecraft.getResourceManager());
            return !slidesLoaded();
        });
        test.config(config -> config.getSleepOverlay().enabled = true);
        test.waitFor("the slides to load again", REACTION_TIMEOUT, SwitchedOffClientTests::slidesLoaded);
    }

    static void comfortRequests(ClientTestContext test) {
        test.then(() -> ClientTestWorld.lookAtBed(test));
        test.hold(test.minecraft.options.keyShift);
        listen(test, "with comfort on", true);
        test.config(config -> config.getComfort().enabled = false);
        listen(test, "with comfort off", false);
        test.config(config -> {
            config.getComfort().enabled = true;
            config.getPersonal().showComfortTooltip = false;
        });
        listen(test, "with the tooltip off", false);
        test.config(config -> config.getPersonal().showComfortTooltip = true);
        listen(test, "with everything on again", true);
    }

    private static void listen(ClientTestContext test, String when, boolean expected) {
        test.then(ClientPacketLog::clear);
        test.idle(LISTENING);
        test.then(() -> {
            long requests = ClientPacketLog.comfortRequests();
            test.note(when + ": " + requests + " requests");
            if (requests > 0 != expected) {
                throw new AssertionError(when + " the client sent " + requests + " comfort requests");
            }
        });
    }
}
