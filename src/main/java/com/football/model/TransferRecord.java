package com.football.model;

/**
 * Records a player buy or sale transfer transaction (0..* per Player).
 */
public class TransferRecord {

    private String transferId;
    private String saleId;
    private String buyId;
    private String seasonYear;
    private double transferFee;
    private String contractType;
    private boolean isCompleted;
    private Player player;

    public TransferRecord() {
    }

    public TransferRecord(String transferId, String saleId, String buyId, String seasonYear,
                          double transferFee, String contractType, boolean isCompleted) {
        this.transferId = transferId;
        this.saleId = saleId;
        this.buyId = buyId;
        this.seasonYear = seasonYear;
        this.transferFee = transferFee;
        this.contractType = contractType;
        this.isCompleted = isCompleted;
    }

    /**
     * Marks a player sale transaction as completed and updates player history if linked.
     */
    public void recordSaleTransaction() {
        this.isCompleted = true;
        if (player != null) {
            player.addTransferRecord(this);
            player.addPlayerHistoryEntry("Sold in " + seasonYear + " (Fee: " + transferFee + ", Sale ID: " + saleId + ")");
        }
    }

    /**
     * Marks a player purchase transaction as completed and updates player history if linked.
     */
    public void recordBuyTransaction() {
        this.isCompleted = true;
        if (player != null) {
            player.addTransferRecord(this);
            player.addPlayerHistoryEntry("Bought in " + seasonYear + " (Fee: " + transferFee + ", Buy ID: " + buyId + ")");
        }
    }

    public String getTransferId() {
        return transferId;
    }

    public void setTransferId(String transferId) {
        this.transferId = transferId;
    }

    public String getSaleId() {
        return saleId;
    }

    public void setSaleId(String saleId) {
        this.saleId = saleId;
    }

    public String getBuyId() {
        return buyId;
    }

    public void setBuyId(String buyId) {
        this.buyId = buyId;
    }

    public String getSeasonYear() {
        return seasonYear;
    }

    public void setSeasonYear(String seasonYear) {
        this.seasonYear = seasonYear;
    }

    public double getTransferFee() {
        return transferFee;
    }

    public void setTransferFee(double transferFee) {
        this.transferFee = transferFee;
    }

    public String getContractType() {
        return contractType;
    }

    public void setContractType(String contractType) {
        this.contractType = contractType;
    }

    public boolean isCompleted() {
        return isCompleted;
    }

    public void setCompleted(boolean completed) {
        this.isCompleted = completed;
    }

    public Player getPlayer() {
        return player;
    }

    public void setPlayer(Player player) {
        this.player = player;
    }

    @Override
    public String toString() {
        return "TransferRecord{transferId='" + transferId + "', seasonYear='" + seasonYear
                + "', transferFee=" + transferFee + ", completed=" + isCompleted + "}";
    }
}
