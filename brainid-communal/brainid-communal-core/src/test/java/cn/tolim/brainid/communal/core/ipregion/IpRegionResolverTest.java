package cn.tolim.brainid.communal.core.ipregion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

class IpRegionResolverTest {

    private final IpRegionResolver resolver = IpRegionResolver.fromClasspath();

    @Test
    void resolvesPublicIpv4Address() {
        Optional<IpRegion> region = resolver.resolve("114.114.114.114");

        assertThat(region).isPresent();
        assertThat(region.orElseThrow().country()).isNotBlank();
    }

    @Test
    void resolvesPublicIpv6Address() {
        Optional<IpRegion> region = resolver.resolve("2400:3200::1");

        assertThat(region).isPresent();
        assertThat(region.orElseThrow().country()).isNotBlank();
    }

    @Test
    void rejectsBlankAddress() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> resolver.resolve(" "))
                .withMessage("ip must not be blank");
    }

    @Test
    void rejectsMalformedAddress() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> resolver.resolve("not-an-ip"))
                .withMessageStartingWith("invalid ip: ");
    }

    @Test
    void resolvesFromMultipleThreads() throws Exception {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Optional<IpRegion>>> futures = IntStream.range(0, 64)
                    .mapToObj(index -> executor.submit(() -> resolver.resolve("114.114.114.114")))
                    .toList();
            for (Future<Optional<IpRegion>> future : futures) {
                assertThat(future.get()).isPresent();
            }
        }
    }

    @Test
    void returnsEmptyWhenDatabaseHasNoSegmentForAddress() {
        assertThat(resolver.resolve("::1")).isEmpty();
    }

    @Test
    void marksReservedRanges() {
        IpRegion loopback = resolver.resolve("10.0.0.1").orElseThrow();

        assertThat(loopback.isReserved()).isTrue();
        assertThat(loopback.country()).isEqualTo("Reserved");
    }

    @Test
    void resolvesIpv4MappedIpv6ThroughIpv4Database() {
        IpRegion mapped = resolver.resolve("::ffff:114.114.114.114").orElseThrow();
        IpRegion plain = resolver.resolve("114.114.114.114").orElseThrow();

        assertThat(mapped).isEqualTo(plain);
    }

    @Test
    void resolvesMixedAddressFamiliesConcurrently() throws Exception {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Optional<IpRegion>>> futures = IntStream.range(0, 64)
                    .mapToObj(index -> executor.submit(() -> resolver.resolve(
                            index % 2 == 0 ? "114.114.114.114" : "2400:3200::1")))
                    .toList();
            for (Future<Optional<IpRegion>> future : futures) {
                assertThat(future.get()).isPresent();
            }
        }
    }
}