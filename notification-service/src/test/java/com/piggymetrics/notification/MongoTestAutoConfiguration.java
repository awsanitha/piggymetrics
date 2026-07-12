package com.piggymetrics.notification;

import de.flapdoodle.embed.mongo.config.MongodConfig;
import de.flapdoodle.embed.mongo.config.MongoCmdOptions;
import de.flapdoodle.embed.mongo.config.Net;
import de.flapdoodle.embed.mongo.distribution.Versions;
import de.flapdoodle.embed.process.distribution.Version;
import de.flapdoodle.embed.process.runtime.Network;
import org.springframework.boot.autoconfigure.mongo.embedded.EmbeddedMongoProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.net.InetAddress;

/**
 * Test configuration to override the embedded MongoDB config.
 * Required because Flapdoodle 3.x passes --nojournal by default,
 * which is not supported by MongoDB 6.0+.
 */
@Configuration
public class MongoTestAutoConfiguration {

    @Bean
    public MongodConfig mongodConfig(EmbeddedMongoProperties embeddedProperties) throws IOException {
        InetAddress host = InetAddress.getByName("127.0.0.1");
        return MongodConfig.builder()
                .version(Versions.withFeatures(Version.of(embeddedProperties.getVersion())))
                .cmdOptions(MongoCmdOptions.builder()
                        .useNoJournal(false)
                        .useNoPrealloc(false)
                        .build())
                .net(new Net(host.getHostAddress(), Network.freeServerPort(host), Network.localhostIsIPv6()))
                .build();
    }
}
