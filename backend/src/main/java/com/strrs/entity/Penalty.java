package com.strrs.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "penalties")
public class Penalty {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "violation_id", nullable = false)
    private Violation violation;

    @Column(name = "vehicle_type", nullable = false, length = 40)
    private String vehicleType = "ALL";

    @Column(name = "first_offence_fine", precision = 10, scale = 2)
    private BigDecimal firstOffenceFine;

    @Column(name = "repeat_offence_fine", precision = 10, scale = 2)
    private BigDecimal repeatOffenceFine;

    @Column(name = "imprisonment", length = 100)
    private String imprisonment;

    @Column(name = "licence_action", length = 150)
    private String licenceAction;

    @Column(name = "notes", length = 255)
    private String notes;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Violation getViolation() {
        return violation;
    }

    public void setViolation(Violation violation) {
        this.violation = violation;
    }

    public String getVehicleType() {
        return vehicleType;
    }

    public void setVehicleType(String vehicleType) {
        this.vehicleType = vehicleType;
    }

    public BigDecimal getFirstOffenceFine() {
        return firstOffenceFine;
    }

    public void setFirstOffenceFine(BigDecimal firstOffenceFine) {
        this.firstOffenceFine = firstOffenceFine;
    }

    public BigDecimal getRepeatOffenceFine() {
        return repeatOffenceFine;
    }

    public void setRepeatOffenceFine(BigDecimal repeatOffenceFine) {
        this.repeatOffenceFine = repeatOffenceFine;
    }

    public String getImprisonment() {
        return imprisonment;
    }

    public void setImprisonment(String imprisonment) {
        this.imprisonment = imprisonment;
    }

    public String getLicenceAction() {
        return licenceAction;
    }

    public void setLicenceAction(String licenceAction) {
        this.licenceAction = licenceAction;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}
