---
title: Customer Spawner Blocks
---

## Customer Spawner Blocks

A customer spawner block is the starting point for this mod.  Where you place it is where your
customers will spawn and what you place inside of it determines what your customers will want to
buy from you.

Customers only spawn where they have enough vertical clearance and a 2x2 surface made from solid
blocks, slabs, carpet, or stairs.

Open the Customer Spawner interface and change its **Max** setting to control the maximum number
of customers for that individual spawner. Customers that are done buying and are leaving do not
count toward this maximum.

Breaking a customer or supplier spawner that still contains items asks for confirmation. Cancel or
press Escape to keep the configured spawner in place.

When a Customer Spawner is broken, its spawning mode and level settings are retained on the Spawner item.
All configured offer items and pet-cost items are dropped normally. Preset Spawners can include locked
offer or pet-cost items; locked items stay with the Spawner item and cannot be moved or removed from its
interface. A retained spawning mode also changes the side texture shown on the Spawner item in inventories
and when held.

### Customer Spawner addons

Craft a Customer Pets Addon by surrounding a bone with eight emeralds. It is also available in the Customers
creative tab. Place it next to any horizontal side of a Customer Spawner. Addons can also connect through other addons that lead to a spawner. The top and bottom
markings point toward the next block in the chain. If the connection breaks, the addon looks for another
route to a spawner and shows the disconnected texture if it cannot find one.

Right-click the Customer Pets Addon to open its configuration. The arrows select a level. For each level,
set the pet chance, toggle individual pets or use **All**, and click a food icon to cycle the food for that pet.
In manual pricing mode, place the pet-food payment in the slot to the right. In automatic mode, the screen
shows the calculated payment for the first enabled pet with a price, or for the pet row under the cursor.
The addon uses the active level's settings when that level's pet chance in the Customer Spawner is 0%.
If the spawner's own pet chance is above 0%, the spawner handles pet spawning for that level. Multiple
connected addons can each try to spawn a pet, up to one pet per customer.

### Creating Spawners With Presets

Server operators and datapacks can create preset Customer Spawner items with vanilla item components.
The following command creates a named Breakfast spawner with every currently supported preset setting
shown for its first level:

```mcfunction
/give @s customers:customer_spawner_block[
  custom_name='{"text":"Breakfast Customers"}',
  custom_data={
    "customers:customer_spawner_settings": {
      mode: "breakfast",
      icon: "preset_pack:textures/icons/breakfast.png",
      level_settings: [
        {
          required_stars: 2.5f,
          max_customers: 12,
          pet_percentage: 0.25f,
          enabled_pets: [
            {id: "minecraft:cat", food: "minecraft:cod"}
          ],
          enabled_appearances: [
            "customers:default"
          ],
          automatic_cost: false,
          rows: [
            {
              items: [{id: "minecraft:bread", count: 4}],
              cost: {id: "minecraft:emerald", count: 2}
            }
          ]
        }
      ]
    }
  }
]
```

The formatting is for readability; remove line breaks before entering the command in chat or an `.mcfunction`
file. `mode` may be `continuous`, `manual`, `day`, `night`, `breakfast`, `lunch`, or `dinner`. Each object in
`level_settings` configures one level, up to eight levels. Change the appearance and pet IDs to values available
in the installed modpack. Each level accepts up to six `rows`; a row accepts up to eight `items` and an optional
`cost`. Item objects use `id` and an optional `count` (default 1). Every supplied item is locked when placed.
`enabled_pets` is an optional list of pet IDs. Each entry may specify a `food` item ID to override that pet's
default food. Other preset setting names use snake_case, matching Minecraft data files and item components.
Spawner inventory size and lock flags are managed internally.
The optional `icon` is a texture resource location available on every player's client through a mod or resource
pack. It appears as a cutout on top of both the placed block and its item model.

#### Presets from data files

Mods and datapacks can add Customer Spawner presets at
`data/<namespace>/customers/customer_spawner_presets/<name>.json`. Each file creates a named item in the
Customers creative tab. The built-in `cookies_and_milk` preset is at
`data/customers/customers/customer_spawner_presets/cookies_and_milk.json`:

```json
{
  "name": "Cookies & Milk Customers",
  "icon": "minecraft:textures/item/cookie.png",
  "settings": {
    "mode": "night",
    "level_settings": [
      {
        "automatic_cost": true,
        "rows": [
          {"items": [{"id": "minecraft:cookie", "count": 3}]},
          {"items": [{"id": "minecraft:milk_bucket"}]}
        ]
      }
    ]
  }
}
```

The `settings` object accepts the same fields as `customers:customer_spawner_settings` in the command above.
An optional `conditions` array on the preset or a stack in a row must pass in full.
Use `customers:mod_loaded` with `modid`, `customers:item_exists` with `item`,
`customers:not` with a nested `value`, or `customers:or` with a list of `values`.
An excluded preset is unavailable by ID and in the Customers tab. Excluded or unregistered stacks
are removed before filling inventory, and rows whose items were all removed are skipped.
A row with an unregistered explicit cost is also skipped.

```json
{
  "name": "Delightful Farm Stand Customers",
  "icon": "farmersdelight:textures/item/tomato.png",
  "conditions": [
    {
      "type": "customers:mod_loaded",
      "modid": "farmersdelight"
    }
  ],
  "settings": {
    ...
  }
}
```
```json
{
  "name": "Cookies & Milk Customers",
  "icon": "minecraft:textures/item/cookie.png",
  "settings": {
    "mode": "night",
    "level_settings": [
      {
        "automatic_cost": true,
        "rows": [
          {"items": [{"id": "minecraft:cookie", "count": 3}]},
          {
            "items": [
              {
                "id": "minecraft:milk_bucket",
                "conditions": [
                  {
                    "type": "customers:not",
                    "value": {
                      "type": "customers:item_exists",
                      "item": "farmersdelight:milk_bottle"
                    }
                  }
                ]
              },
              {
                "id": "farmersdelight:milk_bottle",
                "conditions": [
                  {
                    "type": "customers:item_exists",
                    "item": "farmersdelight:milk_bottle"
                  }
                ]
              }
            ]
          }
        ]
      }
    ]
  }
}
```

An `icon` is optional. To give this preset by ID, use:

```mcfunction
/give @s customers:customer_spawner_block[custom_data={"customers:preset":"customers:cookies_and_milk"}]
```

The preset is copied onto the item when it enters a player's inventory or when placed. A preset item kept in
a container resolves when a player takes it out or places it. The copied settings stay on the item after the
Spawner is broken, including if the preset file later changes or is removed.

During timed shifts, the customer maximum starts low, ramps up to the spawner's configured
maximum, and ramps down over the final portion of the shift. The longer
Day and Night Shifts ramp up more gradually than the shorter meal shifts.

![customer-spawners.png](screenshots/customer-spawners.png)

### Crafting Customer Spawner Blocks

You can craft a customer spawner block from a bed surrounded by 8 emeralds.

### Spawning Modes

The customer spawning modes are mostly around time or shifts, do you configure the spawning mode
with a Clock.  Hold a Clock and right-click the customer spawner block to cycle through the
spawning modes.  Each spawning mode change will show a message with the change and change the
block texture.

* ![Continuous mode](assets/images/mode_continuous.png) **Continuous / Default** - The default mode will try to continuously keep 4 customers spawned.
* ![Day Shift mode](assets/images/mode_day.png) **Day Shift** - This mode will keep spawning customers, but only when it's daytime from
  5am - 7pm.
* ![Night Shift mode](assets/images/mode_night.png) **Night Shift** - This mode will keep spawning customers, but only when it's nighttime from
  7pm to 5am.
* ![Breakfast Shift mode](assets/images/mode_breakfast.png) **Breakfast Shift** - This mode will keep spawning customers from 5:30am - 10:30am -
  A little over 4 minutes.
* ![Lunch Shift mode](assets/images/mode_lunch.png) **Lunch Shift** - This mode will keep spawning customers from 11:30am - 3:30pm -
  Just under 3 1/2 minutes.
* ![Dinner Shift mode](assets/images/mode_dinner.png) **Dinner Shift** - This mode will keep spawning customers from 4:30pm - 9:00pm -
  Just under 4 minutes.
* ![Manual mode](assets/images/mode_manual.png) **Manual** - This mode only spawns manually with a redstone pulse.

For the time restricted shift modes, the players within 64 blocks of the spawner will get
shift messages, progress bars, and a results screen showing the final score, customer totals,
total items crafted and served, and each participating player's crafted and served item counts.
The star beside a player is their served item count, while the spoon is their crafted item count.
The progress bar shows every item currently
requested, grouped by customer with yellow for normal customers, red for impatient customers,
and green for casual customers.

### Redstone and Customer Spawner

Similar to a hopper, if the Customer Spawner block is in any mode other than Manual and
is receiving power, it will turn off spawning.  This will allow you to turn off getting
new customers when you don't want to deal with them or if you want to use redstone to control
when the shifts are on.

If a Customer Spawner is in Manual mode, a redstone pulse like with a button will spawn a
customer.  This will let you completely customize the spawning with your redstone contraption.

![redstone.png](screenshots/redstone.png)

A comparator facing away from a Customer Spawner outputs signal strength 15 while the spawner is
enabled, its spawn mode is active, and it has items and a connected Pickup Counter. Otherwise it
outputs 0.

![customer-spawner-redstone-comparator.png](screenshots/customer-spawner-redstone-comparator.png)

### Controlling Items For Purchase

To control the items the customers can purchase the customer spawner block also acts like
a container like a chest.  The items or stacks of items you put in the spawner are what
the customers can randomly decide to purchase.

The size of the stack is the limit to how many of that item a customer can ask to buy.
For example if you have put a single apple in the customer spawner the customer will only
ask to buy a single apple.  However, if you put a stack of 5 apples in the customer spawner,
the customer will decide to randomly buy 1 to 5 apples.

The separate 6 rows in the spawner container are used to define how many different items
a customer can decide to buy and what each of those items can be.  Each of the 6 container
rows is a "slot" for a customer to decide to buy from. The first 8 columns on each row
define the items a customer can ask to buy from that row. A customer will only
ask for one item per slot, and it will randomly decide how many slots to buy from from 1 to
the number of rows you have items in.

The 9th column is the **Cost** column for its row. The item and count in that slot are the
price for the full stack configured in the selected sell slot. If a customer randomly asks
for fewer items, the payment is reduced by the same sell-item-to-cost ratio and rounded down,
with a minimum payment of one cost item. For example, if 5 apples cost 2 emeralds, a customer
asking for 3 apples pays 1 emerald.

The maximum number of customers is not controlled by an inventory item. Use the **Max**
setting in the Customer Spawner interface to set a value from 1 through 99 for that
spawner.

Examples:
* Row 1 contains just a single apple - Customer will always ask for a single apple and
  pay a single emerald
* Row 1 contains a stack of 5 apples with a single emerald in its Cost slot - Customer will
  ask for 1 to 5 apples and pay one emerald.
* Row 1 contains a stack of 5 apples and a stack of 5 carrots - Customer will always
  decide to buy either apples or carrots and buy from 1 to 5 of them. The Cost slot sets
  the full-stack price for whichever item is chosen.
* Row 1 contains a stack of 3 chocolate chip cookies and a single pumpkin pie in its first
  8 columns, with a stack of 2 emeralds in its 9th-column Cost slot - Customer will always
  decide to buy chocolate chip cookies or a pumpkin pie.
  If it decides to buy all 3 chocolate chip cookies it pays 2 emeralds; smaller cookie offers
  are scaled down to a minimum of 1 emerald. If it decides to buy the pumpkin pie it pays
  2 emeralds.
* Row 1 contains a single apple. Row 2 contains a single pumpkin pie in its first 8 columns
  and a stack of 2 emeralds in its Cost slot - Customer will decide to buy from 1 to 2
  items. If it decides to only buy 1,
  it will randomly pick which row to buy from.  If it decides to buy 2, it will buy one
  item from each row.

![customer-spawner-inventory.png](screenshots/customer-spawner-inventory.png)

![customer-trades.png](screenshots/customer-trades.png)

The Customer Spawner UI is also where you can chnge the spawner mode, set the max customers,
and enable different customer appearances.

