package com.piggymetrics.auth.config;

import de.flapdoodle.embed.mongo.config.MongoCmdOptions;
import de.flapdoodle.embed.mongo.config.MongodConfig;
import de.flapdoodle.embed.mongo.config.Net;
import de.flapdoodle.embed.mongo.distribution.IFeatureAwareVersion;
import de.flapdoodle.embed.mongo.distribution.Versions;
import de.flapdoodle.embed.process.config.store.DistributionPackage;
import de.flapdoodle.embed.process.config.store.FileSet;
import de.flapdoodle.embed.process.config.store.FileType;
import de.flapdoodle.embed.process.distribution.ArchiveType;
import org.springframework.boot.autoconfigure.mongo.embedded.DownloadConfigBuilderCustomizer;
import org.springframework.boot.autoconfigure.mongo.embedded.EmbeddedMongoProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * Test configuration to fix embedded MongoDB on Amazon Linux 2023 ARM64.
 *
 * <p>Flapdoodle 3.x detects AL2023 as AmazonLinux2 but the AL2 ARM64 MongoDB
 * binaries require OpenSSL 1.0 which is not available on AL2023. Additionally,
 * MongoDB 7.0+ removed the {@code --nojournal} flag that flapdoodle passes by default.
 *
 * <p>This configuration:
 * <ol>
 *   <li>Overrides the package resolver to download the amazon2023 ARM64 MongoDB binary.</li>
 *   <li>Provides a custom {@link MongodConfig} with {@code useNoJournal=false} for MongoDB 7.0+ compatibility.</li>
 * </ol>
 */
@Configuration
public class EmbeddedMongoPackageResolverConfig {

    @Bean
    public DownloadConfigBuilderCustomizer amazonLinux2023MongoPackageCustomizer() {
        return downloadConfigBuilder -> {
            if (isAmazonLinux2023Arm64()) {
                downloadConfigBuilder.packageResolver(distribution -> {
                    String version = distribution.version().asInDownloadPath();
                    FileSet fileSet = FileSet.builder()
                            .addEntry(FileType.Executable, "mongod")
                            .build();
                    return DistributionPackage.of(ArchiveType.TGZ, fileSet,
                            "/linux/mongodb-linux-aarch64-amazon2023-" + version + ".tgz");
                });
            }
        };
    }

    @Bean
    public MongodConfig mongodConfig(EmbeddedMongoProperties embeddedProperties) throws IOException {
        IFeatureAwareVersion version = Versions.withFeatures(
                de.flapdoodle.embed.process.distribution.Version.of(embeddedProperties.getVersion())
        );
        return MongodConfig.builder()
                .version(version)
                .cmdOptions(MongoCmdOptions.builder()
                        .useNoJournal(false)
                        .build())
                .net(new Net())
                .build();
    }

    private boolean isAmazonLinux2023Arm64() {
        String arch = System.getProperty("os.arch", "").toLowerCase();
        boolean isArm64 = arch.contains("aarch64") || arch.contains("arm64");
        if (!isArm64) {
            return false;
        }
        try {
            String content = new String(Files.readAllBytes(Paths.get("/etc/os-release")));
            return content.contains("ID=\"amzn\"") &&
                   (content.contains("VERSION_ID=\"2023\"") || content.contains("VERSION=\"2023\""));
        } catch (IOException e) {
            return false;
        }
    }
}
