package com.football.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Abstract base class for club personnel (Players, Staff, Coaches).
 * Each ClubMember has an optional active Contract (0..1), a preserved contract history (NFR-05),
 * and protected medical notes accessible/modifiable only by HealthCoach (NFR-02).
 */
public abstract class ClubMember extends User {

    private int age;
    private String sex;
    protected String medicalCondition;
    private Contract contract; // 0..1 active contract
    private final List<Contract> contractHistory = new ArrayList<>(); // Preserves previous contracts (NFR-05)

    public ClubMember() {
        super();
        this.medicalCondition = "Healthy";
    }

    public ClubMember(String userId, String name, String email, String passwordHash,
                      int age, String sex, String medicalCondition) {
        super(userId, name, email, passwordHash);
        this.age = age;
        this.sex = sex;
        this.medicalCondition = (medicalCondition != null && !medicalCondition.isBlank())
                ? medicalCondition
                : "Healthy";
    }

    /**
     * Returns a formatted summary of this club member's profile.
     * Medical notes are masked here to enforce medical-data privacy (NFR-02).
     */
    public String viewProfile() {
        String contractInfo = (contract != null && contract.isContractActive())
                ? contract.getContractType() + " (Active)"
                : "No active contract";
        return String.format("Name: %s | Email: %s | Age: %d | Sex: %s | Medical: [Restricted] | Contract: %s",
                getName(), getEmail(), age, sex, contractInfo);
    }

    public String getMedicalCondition() {
        return medicalCondition;
    }

    /**
     * Protected setter corresponding to #setMedicalCondition(notes : String) in the UML diagram.
     * Restricted so external classes cannot freely modify private medical records;
     * intended to be called only by HealthCoach.
     */
    protected void setMedicalCondition(String notes) {
        this.medicalCondition = notes;
    }

    public int getAge() {
        return age;
    }

    public void setAge(int age) {
        this.age = age;
    }

    public String getSex() {
        return sex;
    }

    public void setSex(String sex) {
        this.sex = sex;
    }

    public Contract getContract() {
        return contract;
    }

    /**
     * Sets the active contract (0..1) and automatically preserves any previous contract in contractHistory.
     */
    public void setContract(Contract newContract) {
        if (this.contract != null && this.contract != newContract && !contractHistory.contains(this.contract)) {
            contractHistory.add(this.contract);
        }
        this.contract = newContract;
    }

    /**
     * Returns an unmodifiable list of previous contracts for historical tracking (NFR-05).
     */
    public List<Contract> getContractHistory() {
        return Collections.unmodifiableList(contractHistory);
    }
}
