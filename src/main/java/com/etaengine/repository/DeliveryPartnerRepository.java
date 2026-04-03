package com.etaengine.repository;

import com.etaengine.model.DeliveryPartner;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryPartnerRepository extends JpaRepository<DeliveryPartner, UUID> {

    List<DeliveryPartner> findByIsAvailableTrue();
}
