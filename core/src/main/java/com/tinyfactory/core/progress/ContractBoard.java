package com.tinyfactory.core.progress;

import com.tinyfactory.core.data.ItemType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Today's contracts: the morning's offers, which ones the player accepted, and progress.
 * Shipped products count toward the oldest accepted contract for that product.
 */
public final class ContractBoard {

    private final Random random;
    private final List<Contract> contracts = new ArrayList<>();
    private long nextId = 1;

    public ContractBoard(long seed) {
        this.random = new Random(seed);
    }

    /**
     * Replaces the board with a fresh set of offers.
     *
     * @param products what the player can make (unlocked products)
     * @param special  today's special, whose contracts pay more (may be null)
     */
    public void newDay(List<ItemType> products, int level, ItemType special) {
        contracts.clear();
        if (products.isEmpty()) {
            return;
        }
        List<ItemType> pool = new ArrayList<>(products);
        Collections.shuffle(pool, random);
        for (int i = 0; i < Balance.CONTRACTS_PER_DAY; i++) {
            ItemType product = pool.get(i % pool.size());
            contracts.add(create(product, level, product.equals(special)));
        }
    }

    private Contract create(ItemType product, int level, boolean special) {
        // Cheap products come in bigger batches; higher levels mean bigger orders.
        boolean cheap = product.price() <= 20;
        int min = (cheap ? 6 : 3) + (level - 1);
        int max = (cheap ? 10 : 6) + 2 * (level - 1);
        int quantity = min + random.nextInt(max - min + 1);
        double reward = quantity * product.price() * Balance.CONTRACT_REWARD_MULTIPLIER;
        if (special) {
            reward *= 1 + Balance.SPECIAL_BONUS;
        }
        return new Contract(nextId++, product, quantity, roundTo5(reward), quantity * product.xp());
    }

    static int roundTo5(double amount) {
        return (int) Math.round(amount / 5.0) * 5;
    }

    /** @return false if the contract isn't on offer (already accepted, or not from today) */
    public boolean accept(Contract contract) {
        if (!contracts.contains(contract) || contract.state() != Contract.State.OFFERED) {
            return false;
        }
        contract.accept();
        return true;
    }

    /**
     * Counts shipped products toward accepted contracts, oldest first.
     *
     * @return contracts this shipment completed
     */
    public List<Contract> recordShipment(ItemType product, int count) {
        List<Contract> completed = new ArrayList<>();
        int left = count;
        for (Contract c : contracts) {
            if (left == 0) {
                break;
            }
            if (c.product().equals(product) && c.state() == Contract.State.ACCEPTED) {
                left -= c.deliver(left);
                if (c.state() == Contract.State.COMPLETED) {
                    completed.add(c);
                }
            }
        }
        return completed;
    }

    /** At 18:00: accepted contracts that aren't finished fail. Returns them. */
    public List<Contract> endDay() {
        List<Contract> failed = new ArrayList<>();
        for (Contract c : contracts) {
            if (c.state() == Contract.State.ACCEPTED) {
                c.fail();
                failed.add(c);
            }
        }
        return failed;
    }

    public List<Contract> contracts() {
        return Collections.unmodifiableList(contracts);
    }

    public List<Contract> accepted() {
        return contracts.stream().filter(c -> c.state() == Contract.State.ACCEPTED).toList();
    }
}
