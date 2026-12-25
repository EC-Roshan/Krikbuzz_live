package com.krikbuzz.live.simulator;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SimulatorLeaseRepository extends JpaRepository<SimulatorLease, String> {
}
