package com.nanolend.cbs.data;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class CustomerDataStore {

    private final Map<String, CustomerData> customers = new HashMap<>();
    private final Map<String, List<TransactionData>> transactions = new HashMap<>();

    public CustomerDataStore() {
        seedCustomers();
        seedTransactions();
    }

    private void seedCustomers() {
        customers.put("KE001", new CustomerData(
                "KE001", "Wanjiku Kamau", "wanjiku.kamau@email.co.ke", "+254700000001",
                "29384756", "1990-03-15", "45 Kenyatta Avenue, Nairobi", true));

        customers.put("KE002", new CustomerData(
                "KE002", "Odhiambo Otieno", "odhiambo.otieno@email.co.ke", "+254700000002",
                "31927485", "1985-07-22", "12 Oginga Odinga Street, Kisumu", true));

        customers.put("KE003", new CustomerData(
                "KE003", "Akinyi Nyong'o", "akinyi.nyongo@email.co.ke", "+254700000003",
                "28461539", "1992-11-08", "78 Moi Avenue, Mombasa", true));

        customers.put("KE004", new CustomerData(
                "KE004", "Kipchoge Korir", "kipchoge.korir@email.co.ke", "+254700000004",
                "35724168", "1988-01-30", "23 Uganda Road, Eldoret", true));

        customers.put("KE005", new CustomerData(
                "KE005", "Nafula Wekesa", "nafula.wekesa@email.co.ke", "+254700000005",
                "42196837", "1995-06-12", "56 Mumias Road, Kakamega", true));

        customers.put("KE006", new CustomerData(
                "KE006", "Mutua Kilonzo", "mutua.kilonzo@email.co.ke", "+254700000006",
                "19573624", "1987-09-25", "34 Machakos Town Centre, Machakos", true));

        customers.put("KE007", new CustomerData(
                "KE007", "Chebet Rono", "chebet.rono@email.co.ke", "+254700000007",
                "26841975", "1991-04-18", "89 Moi Highway, Kericho", true));

        customers.put("KE008", new CustomerData(
                "KE008", "Njeri Mwangi", "njeri.mwangi@email.co.ke", "+254700000008",
                "37215864", "1993-12-03", "15 Kimathi Way, Nyeri", true));

        customers.put("KE009", new CustomerData(
                "KE009", "Barasa Simiyu", "barasa.simiyu@email.co.ke", "+254700000009",
                "43869215", "1986-08-14", "67 Webuye Road, Bungoma", true));

        customers.put("KE010", new CustomerData(
                "KE010", "Amina Hassan", "amina.hassan@email.co.ke", "+254700000010",
                "21548736", "1994-02-27", "42 Provincial Road, Garissa", true));
    }

    private void seedTransactions() {
        // KE001 - Wanjiku Kamau (salary worker, stable income)
        transactions.put("KE001", List.of(
                new TransactionData("0100-2847561-001", new BigDecimal("125000.00"),
                        new BigDecimal("85000.00"), new BigDecimal("72000.00"), 8, 0, 15),
                new TransactionData("0100-2847561-001", new BigDecimal("138000.00"),
                        new BigDecimal("85000.00"), new BigDecimal("68000.00"), 6, 0, 18),
                new TransactionData("0100-2847561-001", new BigDecimal("155000.00"),
                        new BigDecimal("90000.00"), new BigDecimal("73000.00"), 7, 0, 22)
        ));

        // KE002 - Odhiambo Otieno (business owner, variable income)
        transactions.put("KE002", List.of(
                new TransactionData("0200-3192748-001", new BigDecimal("340000.00"),
                        new BigDecimal("250000.00"), new BigDecimal("195000.00"), 4, 1, 32),
                new TransactionData("0200-3192748-001", new BigDecimal("395000.00"),
                        new BigDecimal("310000.00"), new BigDecimal("255000.00"), 5, 0, 28),
                new TransactionData("0200-3192748-001", new BigDecimal("280000.00"),
                        new BigDecimal("180000.00"), new BigDecimal("240000.00"), 3, 2, 35)
        ));

        // KE003 - Akinyi Nyong'o (freelancer, irregular income)
        transactions.put("KE003", List.of(
                new TransactionData("0300-2846153-001", new BigDecimal("78000.00"),
                        new BigDecimal("120000.00"), new BigDecimal("95000.00"), 12, 0, 8),
                new TransactionData("0300-2846153-001", new BigDecimal("103000.00"),
                        new BigDecimal("45000.00"), new BigDecimal("20000.00"), 10, 0, 6),
                new TransactionData("0300-2846153-001", new BigDecimal("128000.00"),
                        new BigDecimal("150000.00"), new BigDecimal("125000.00"), 9, 1, 10)
        ));

        // KE004 - Kipchoge Korir (farmer, seasonal income)
        transactions.put("KE004", List.of(
                new TransactionData("0400-3572416-001", new BigDecimal("45000.00"),
                        new BigDecimal("15000.00"), new BigDecimal("12000.00"), 2, 0, 3),
                new TransactionData("0400-3572416-001", new BigDecimal("48000.00"),
                        new BigDecimal("350000.00"), new BigDecimal("340000.00"), 3, 0, 5),
                new TransactionData("0400-3572416-001", new BigDecimal("58000.00"),
                        new BigDecimal("20000.00"), new BigDecimal("10000.00"), 1, 0, 2)
        ));

        // KE005 - Nafula Wekesa (teacher, stable income)
        transactions.put("KE005", List.of(
                new TransactionData("0500-4219683-001", new BigDecimal("62000.00"),
                        new BigDecimal("55000.00"), new BigDecimal("48000.00"), 5, 0, 12),
                new TransactionData("0500-4219683-001", new BigDecimal("69000.00"),
                        new BigDecimal("55000.00"), new BigDecimal("46000.00"), 4, 0, 14),
                new TransactionData("0500-4219683-001", new BigDecimal("78000.00"),
                        new BigDecimal("58000.00"), new BigDecimal("49000.00"), 6, 0, 11)
        ));

        // KE006 - Mutua Kilonzo (contractor, variable income)
        transactions.put("KE006", List.of(
                new TransactionData("0600-1957362-001", new BigDecimal("210000.00"),
                        new BigDecimal("180000.00"), new BigDecimal("150000.00"), 7, 0, 20),
                new TransactionData("0600-1957362-001", new BigDecimal("240000.00"),
                        new BigDecimal("200000.00"), new BigDecimal("170000.00"), 5, 1, 18),
                new TransactionData("0600-1957362-001", new BigDecimal("195000.00"),
                        new BigDecimal("120000.00"), new BigDecimal("165000.00"), 8, 0, 25)
        ));

        // KE007 - Chebet Rono (tea farmer, moderate income)
        transactions.put("KE007", List.of(
                new TransactionData("0700-2684197-001", new BigDecimal("95000.00"),
                        new BigDecimal("75000.00"), new BigDecimal("60000.00"), 3, 0, 7),
                new TransactionData("0700-2684197-001", new BigDecimal("110000.00"),
                        new BigDecimal("80000.00"), new BigDecimal("65000.00"), 4, 0, 9),
                new TransactionData("0700-2684197-001", new BigDecimal("88000.00"),
                        new BigDecimal("70000.00"), new BigDecimal("72000.00"), 2, 0, 6)
        ));

        // KE008 - Njeri Mwangi (nurse, stable income)
        transactions.put("KE008", List.of(
                new TransactionData("0800-3721586-001", new BigDecimal("82000.00"),
                        new BigDecimal("72000.00"), new BigDecimal("58000.00"), 6, 0, 16),
                new TransactionData("0800-3721586-001", new BigDecimal("96000.00"),
                        new BigDecimal("72000.00"), new BigDecimal("55000.00"), 5, 0, 19),
                new TransactionData("0800-3721586-001", new BigDecimal("110000.00"),
                        new BigDecimal("75000.00"), new BigDecimal("61000.00"), 7, 0, 21)
        ));

        // KE009 - Barasa Simiyu (trader, high volume)
        transactions.put("KE009", List.of(
                new TransactionData("0900-4386921-001", new BigDecimal("520000.00"),
                        new BigDecimal("480000.00"), new BigDecimal("410000.00"), 2, 3, 45),
                new TransactionData("0900-4386921-001", new BigDecimal("590000.00"),
                        new BigDecimal("550000.00"), new BigDecimal("480000.00"), 3, 1, 52),
                new TransactionData("0900-4386921-001", new BigDecimal("475000.00"),
                        new BigDecimal("420000.00"), new BigDecimal("465000.00"), 1, 2, 48)
        ));

        // KE010 - Amina Hassan (shopkeeper, moderate income)
        transactions.put("KE010", List.of(
                new TransactionData("1000-2154873-001", new BigDecimal("145000.00"),
                        new BigDecimal("120000.00"), new BigDecimal("98000.00"), 4, 0, 22),
                new TransactionData("1000-2154873-001", new BigDecimal("162000.00"),
                        new BigDecimal("135000.00"), new BigDecimal("115000.00"), 5, 0, 25),
                new TransactionData("1000-2154873-001", new BigDecimal("138000.00"),
                        new BigDecimal("110000.00"), new BigDecimal("134000.00"), 3, 1, 20)
        ));
    }

    public CustomerData getCustomer(String customerNumber) {
        return customers.get(customerNumber);
    }

    public List<TransactionData> getTransactions(String customerNumber) {
        return transactions.getOrDefault(customerNumber, new ArrayList<>());
    }

    public boolean customerExists(String customerNumber) {
        return customers.containsKey(customerNumber);
    }

    public record CustomerData(
            String customerNumber,
            String fullName,
            String email,
            String phoneNumber,
            String nationalId,
            String dateOfBirth,
            String address,
            boolean active
    ) {}

    public record TransactionData(
            String accountNumber,
            BigDecimal monthlyBalance,
            BigDecimal creditTransactionsAmount,
            BigDecimal debitTransactionsAmount,
            int atmTransactionsNumber,
            int bouncedChequesDebitNumber,
            int alternativeChannelTransactions
    ) {}
}
