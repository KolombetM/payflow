package dev.kolombetm.payflow.account;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.UUID;
@Entity
@Table(name="accounts")
public class Account {
    @Id
    private UUID id;
    private UUID ownerId;
    private String ownerName;
    private BigDecimal balance;
    private Currency currency;
    @Enumerated(EnumType.STRING)
    private AccountType type;
    @Column(insertable = false, updatable = false)
    private Instant createdAt;

    @Version
    private Long version;

    protected Account(){}

    public Account(UUID ownerId,String ownerName, Currency currency) {
        this.id = UUID.randomUUID();
        this.ownerId = ownerId;
        this.ownerName = ownerName;
        this.currency = currency;
        this.type = AccountType.CUSTOMER;
        this.balance = BigDecimal.ZERO;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    protected void setBalance(BigDecimal balance) {
        this.balance = balance;
    }

    public Currency getCurrency() {
        return currency;
    }

    public AccountType getType() {
        return type;
    }
}
