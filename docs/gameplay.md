---
title: Gameplay and Shifts
---

## Gameplay and Shifts

If your Customer Spawner Block is ser to a mode other than Continuous and Manual,
you and other players will be working within shifts that have a start and end.  You
will get a progress bar that shows the shift, a progress bar that ticks down to the
end, and a heads up view of what all active customers want for that shift.

![orders-in-progress-bar.png](screenshots/orders-in-progress-bar.png)

At the end of a shift where at least one player or Automated system crafted or served an
item, you and the other players will get a scoreboard showing how well you did. Automated
activity appears with redstone as its profile image. Along with the number of stars earned
for that shift, the scoreboard shows a green checkmark when you earned enough stars to pass
the current level:

![scoreboard.png](screenshots/scoreboard.png)

### Serving streaks and tips

Serving every item a customer requests raises the spawner's serving streak by 0.2 by default. A customer who
gives up lowers it by 2.0. The [configuration](configuration.md) lets you change both amounts or disable
streaks and tips.

The streak has four levels, shown as an effect for nearby players who served or crafted items for that spawner.
The effect is a visual indicator and has no other effect on the player. It clears when the spawner stops spawning
or the player moves more than 64 blocks away.

A tip is one extra item of the payment the customer gave. Tips drop beside the customer.
Trades completed entirely by automation do not earn tips. A spawner below Serving Streak I has a 0% tip chance.

| Icon | Name | Description                                                                  |
| --- | --- |------------------------------------------------------------------------------|
| ![Serving Streak I icon](screenshots/serving_streak_1.png) | Serving Streak I | 25% chance to earn a tip when serving an item to a customer.                 |
| ![Serving Streak II icon](screenshots/serving_streak_2.png) | Serving Streak II | Good service.  50% chance to earn a tip when serving an item to a customer.  |
| ![Serving Streak III icon](screenshots/serving_streak_3.png) | Serving Streak III | Great service!  75% chance to earn a tip when serving an item to a customer. |
| ![Serving Streak IV icon](screenshots/serving_streak_4.png) | Serving Streak IV | You are on fire!  Guarantees a tip when serving an item to a customer.       |

### Levels and Leaderboards

Customer Spawner Blocks support a progression of levels, with each level configured in the
Customer Spawner UI. Each level has a required number of stars, and the Customer Leaderboard
stores players' previous shift scores to determine which level a spawner should use.

#### Configuring Levels

You can configure up to eight levels in the Customer Spawner UI. Each level has its own
inventory of items customers want to buy, maximum number of customers, enabled appearances,
and number of stars required to pass the level.

![level1.png](screenshots/level1.png)

![level2.png](screenshots/level2.png)

![level3.png](screenshots/level3.png)

Use earlier levels for simpler shifts with fewer item options, easier items to craft, and
fewer customers. Later levels can increase the variety and complexity of requested items
and raise the maximum number of customers. When a shift starts, the Customer Spawner reviews
all players in the area against the closest Customer Leaderboard and their saved scores. It
finds the lowest level those players should be on and uses that level for the shift.

#### Leaderboards

The Customer Leaderboard stores each Customer Spawner shift score by spawner, mode, level,
and player. Place a Customer Leaderboard in your build so players can see how they and others
are doing. It shows the stars each player earned for a level and a green checkmark when that
player has passed the level.

![leaderboard-block.png](screenshots/leaderboard-block.png)

![leaderboard.png](screenshots/leaderboard.png)

Craft a Customer Leaderboard with stripped logs around an iron ingot, paper, emerald, and
ink sac.

![leaderboard-crafting.png](screenshots/leaderboard-crafting.png)

