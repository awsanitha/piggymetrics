package com.piggymetrics.notification;

import de.flapdoodle.embed.mongo.config.MongoCmdOptions;
import de.flapdoodle.embed.mongo.config.MongodConfig;
import de.flapdoodle.embed.mongo.config.Net;
import de.flapdoodle.embed.mongo.distribution.Version;
import java.net.InetAddress;
import de.flapdoodle.embed.process.runtime.Network;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;

/**
 * Test-only configuration that provides a custom MongodConfig for embedded MongoDB.
 * This overrides the Spring Boot auto-configured MongodConfig to explicitly disable
 * --nojournal, --noprealloc, and --smallfiles, which are not supported by MongoDB 7.x
 * (the version compatible with Amazon Linux 2023 ARM64).
 */
@Configuration
@ConditionalOnClass(name = "de.flapdoodle.embed.mongo.MongodExecutable")
public class EmbeddedMongoTestConfig {

    @Bean
    public MongodConfig mongodConfig() throws IOException {
        return MongodConfig.builder()
                .version(Version.V4_4_16)
                .cmdOptions(MongoCmdOptions.builder()
                        .useNoPrealloc(false)
                        .useSmallFiles(false)
                        .useNoJournal(false)
                        .build())
                .net(new Net(Network.freeServerPort(InetAddress.getLocalHost()), Network.localhostIsIPv6()))
                .build();
    }
}
