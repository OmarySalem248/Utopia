# Economy: credits, wages, sales and the Exomarket

Dec 9, 2026

Money in Utopia is **credits**. Code is in `engine.economy`; the Exomarket and `SellOrder` are in `engine.buildings`.

## Where credits live

| Holder | Class | Start | Who can spend it |
| --- | --- | --- | --- |
| Player pool | `Treasury` (on `Colony`) | 1000 | The player: wages, transfers into industries, Utopilab utopians (`Treasury.spend`) |
| Industry budgets | `Treasury` (one per `Industry`: Farming, Engineering, Woodcutting, Mining) | 0 | Only wages of that industry's workers. The player can never take them back out |
| Colonist wallets | `Wallet` (on `Colonist`) | 100 each | The colonist: café meals, Internal Market purchases |

The player moves credits pool → industry with `Treasury.transferToIndustry` (one-way). `Profession.getIndustry()` says which industry pays a profession: Farmer, Engineer (Engineering), Woodcutter and Miner have one; Barista and Trader don't and are paid from the pool only.

## Wages

- One hourly wage per profession (`Treasury.getWage/setWage`, default 5; Unemployed 0), set in the **Economy** view.
- A colonist's pay is `wage × ColonistCareer.getPayMultiplier()`. The multiplier is the hook for raises from career proficiency (1.0 for now). Because it multiplies the base wage, cutting a profession's wage cuts experienced workers' pay too.
- `Payroll` is a `Tickable` scheduled every 60 ticks by `Game`. On the hour it pays every colonist with a workplace whose `WorkSchedule` had them working in the hour just ended: from their industry's budget first, then the player pool for the rest (`Treasury.payWage`). It logs one summary line per hour.
- **Unpaid hours**: if the two together can't pay, the hour goes unpaid: a moodlet of anger and fear (`MOOD_SYSTEM.md`), `Colonist.unpaidHours` +1, Notable timeline entry. A paid hour takes off only one. The count lives on the colonist, so it survives quitting, firing and rehiring; it only gets back to 0 through paid hours.
- **Quitting**: with more than 24 unpaid hours (`Colonist.wantsToQuit()`), `ActionManager` unassigns them once their shift is over and the work is put down (Important timeline entry).
- **Strikes** (later): `Colonist.getWorkStance()` returns `WORKING`; `STRIKING` is reserved.
- **Hiring**: `AssignAction` refuses unless the colonist's industry budget plus the player pool can cover 24 hours of their pay (`Treasury.canCover`).

## Sales and the three-way split

Every sale is divided by the selling building's `SaleSplit`: a player share, a share for the colonist who sold, and shares for any industries the player adds. Shares are whole percentages and must total 100; the player edits them in the building's panel (`SplitEditor`). Seller and industry shares round down; the rounding remainder goes to the player. The seller's share goes to their wallet, on top of their wages.

| Building | Seller | Default split |
| --- | --- | --- |
| Café (`Restaurant`) | Serving barista | 20% player, 40% barista, 40% Farming |
| Exomarket | Trader | 60% player, 10% trader, 20% Engineering, 10% Mining |
| Internal Market | Serving trader | 20% player, 30% trader, 30% Engineering, 10% Mining, 10% Woodcutting |

A sale is announced with a `SaleEvent` (total, split, seller, what) on the economy bus; `EconomyHandlers` hands it to `Treasury.applySale`, so colonists never touch `Colony`.

### Café meals

- Prices are on the food (`Preparable.getPrice()`): Muffin 10, Smoothie 5.
- `Restaurant.chooseFor(customer)` only picks what the customer's wallet can pay for. Staff meals (`chooseFor(barista, true)`) are free: no payment, no split.
- `Restaurant.placeOrder` takes the price from the customer's wallet and the `Order` holds it. A cancelled order refunds it; on hand-over the barista fires a `SaleEvent` with it.

### The Exomarket

- Every new world has one: `GameMap.getBasicMap()` places it at (4, 9). It employs up to 2 Traders. The starting colony has one Trader, Pierce.
- List prices (`PriceList`, every price a multiple of 10, shared by both markets): Stone 10, Wood 20, Uberry Seed 10, Utopiberry 10, Utopia Bar 20, Copper Ore 50, Iron Ore 60, Gold Ore 150, Ruby 400, Diamond 600, Copper Ingot 70, Iron Ingot 80, Gold Ingot 190, Wooden Chair 300, Wooden Table 600.
- **Export tax**: outside buyers pay the list price + `Exomarket.EXPORT_TAX_PCT` (10%, rounded down), e.g. a chair sells for 330. The whole amount goes through the split.
- The player puts goods up for sale in the market panel (`MarketPanel`, both markets): a `SellOrder` (item, quantity), cancellable.
- `TraderAction` (see `COLONIST_ACTIONS.md`) fetches the goods from storage into the market and sells them: `Exomarket.sell(order)` takes them out of the market's inventory and returns the credits, then the trader fires a `SaleEvent`.

### Internal Markets

- Buildable (70 Wood, 70 Stone, 2 Traders), `BuildingType.MARKET`. Same sell orders and panel as the Exomarket; `Market` is the shared base.
- Utopians buy one item at a time at the list price, from their wallet, from an on-duty trader (`ShopAction` → `BuyInteraction` → `InternalMarket.buy`), then fire a `SaleEvent` with the trader as seller. What sends them shopping is a desire: see `CRAFTING_SYSTEM.md`.

## UI

- Stats row: player credits.
- **Economy** view (`EconomyPanel`): player credits, industry budgets with a transfer button, wage per profession, recent transactions.
- Market panel (`MarketPanel`, Exomarket and Internal Markets): sell form, open orders, traders, stock, price list (with the buyer's taxed price at the Exomarket), split editor. Café panel: menu prices and split editor.
- Advanced Stats → Finances: wallet, hourly pay, unpaid hours, recent income and spending. Advanced Stats → Wants: the Utopian's desires and their urgency.
