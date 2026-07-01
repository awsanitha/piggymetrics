package com.piggymetrics.notification;

import de.flapdoodle.embed.mongo.distribution.Version;
import de.flapdoodle.embed.mongo.transitions.Mongod;
import de.flapdoodle.embed.mongo.transitions.RunningMongodProcess;
import de.flapdoodle.reverse.TransitionWalker;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.context.support.TestPropertySourceUtils;

/**
 * ApplicationContextInitializer that starts flapdoodle 4.x embedded MongoDB for tests.
 * This replaces Spring Boot 2.0.3's built-in EmbeddedMongoAutoConfiguration which only
 * supports x86_64. Flapdoodle 4.x supports ARM64 (aarch64) via the packageresolver module.
 *
 * The MongoDB instance is started once (static) and shared across all tests.
 * Spring Boot's EmbeddedMongoAutoConfiguration is automatically disabled because
 * flapdoodle 4.x no longer provides the MongodStarter class that the old auto-configuration
 * checks for via @ConditionalOnClass(MongodStarter.class).
 */
public class EmbeddedMongoContextInitializer
        implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    private static final TransitionWalker.ReachedState<RunningMongodProcess> MONGOD_PROCESS;
    private static final int MONGO_PORT;

    static {
        try {
            MONGOD_PROCESS = Mongod.instance().start(Version.Main.V7_0);
            MONGO_PORT = MONGOD_PROCESS.current().getServerAddress().getPort();
            Runtime.getRuntime().addShutdownHook(new Thread(MONGOD_PROCESS::close));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to start embedded MongoDB for tests", e);
        }
    }

    @Override
    public void initialize(ConfigurableApplicationContext applicationContext) {
        TestPropertySourceUtils.addInlinedPropertiesToEnvironment(applicationContext,
                "spring.data.mongodb.port=" + MONGO_PORT);
    }
}
