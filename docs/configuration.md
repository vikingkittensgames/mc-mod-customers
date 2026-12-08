---
title: Configuration
---

## Configuration

| Name | Config property | Description | Default |
| --- | --- | --- |---------|
| Customer Spawner Recipe | `enableCustomerSpawnerBlockRecipe` | Enables the crafting recipe for the Customer Spawner Block. | `true`  |
| Supplier Spawner Recipe | `enableSupplierSpawnerBlockRecipe` | Enables the crafting recipe for the Supplier Spawner Block. | `true`  |
| Customer Leaderboard Recipe | `enableCustomerLeaderboardBlockRecipe` | Enables the crafting recipe for the Customer Leaderboard Block. | `true` |
| Maximum Counter Distance | `maxCounterDistance` | Sets the maximum distance in blocks between a Customer Spawner and the counters its customers can find. | `64`    |
| Max Leaderboard Distance | `maxLeaderboardDistance` | Sets the maximum distance in blocks between a Customer Spawner and the Customer Leaderboard where its shift scores are saved. | `64` |
| Maximum Customers | `maxCustomers` | Sets the maximum number of customers that each Customer Spawner tries to keep spawned. | `4`     |
| Customer Give Up Seconds | `customerGiveUpSeconds` | Sets how many seconds a customer waits without completing a trade before giving up and leaving. | `120`   |
| Served Streak Enabled | `servedStreakEnabled` | Enables streak scores, their visual effects, and tips. | `true` |
| Served Streak Increase | `servedStreakIncrease` | Adds this nonnegative amount when a customer is fully served. | `0.2` |
| Served Streak Penalty | `servedStreakPenalty` | Adds this nonpositive amount when a customer gives up. | `-2.0` |
| Enable Build Commands | `enableBuildCommands` | Enables the customer and supplier build inspection commands. | `false` |
| Enable Quick Sell | `enableQuickSell` | Enables selling directly to a customer by right-clicking while holding enough of a wanted item in the main hand. | `true` |
| Customers are Invulnerable | `customersAreInvulnerable` | Prevents customers, their pets, and suppliers from taking damage. | `true` |
| Enable Economy / Cost Suggestions | `enableEconomy` | Enables economy-backed cost suggestions and automatic costs. | `true` |
| Use Village Shop System Costs | `economyUseVillagerShopSystem` | Uses Village Shop System costs when that mod is installed. | `true` |
| Use ProjectE Costs | `economyUseProjectE` | Uses ProjectE EMC costs when that mod is installed. | `true` |
| Force Automatic Item Costs | `forceAutoCost` | Forces automatic costs for every spawner and hides the cost toggle. | `false` |
