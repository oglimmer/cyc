API documentation
========================================

<h2>Start here</h2>

Your script exports one object with your hooks. The engine calls them during the game:

```js
/** @type {Hooks} */
export default {
    launch({ company }) {
        company.menu.add("Kebab", [Food.CHICKEN_MEAT, Food.BREAD], 3);
    },
    daily({ company }, stats) {
        company.grocer.order(Food.CHICKEN_MEAT, 100);
        company.grocer.order(Food.BREAD, 100);
    },
};
```

* <a href="global.html#Hooks">Hooks</a>: all 7 hooks and when the engine calls them.
* <a href="Game.html">Game</a>: the first parameter of every hook. It gives you the <a href="Company.html">Company</a>.
* <a href="global.html">Globals</a>: the constants `Food`, `Job` and `Accessory`.

<h2>General hints</h2>

* You never create objects yourself. You get everything from the game, for example the food you ordered with `company.grocer.order(...)` comes in the `foodDelivery` hook.
* Lists work like read-only arrays: `company.establishments.length`, `company.establishments[0]`, `for (const est of company.establishments)`.
* Old scripts with `company.doDaily = function() {...}` still work. The engine runs a script in the new style only if a line starts with `export default`.

<h2>Class categories</h2>

* Central entities: ApplicationProfile, Company, Employee, Establishment, FoodUnit, Game, Grocer, HumanResources, MenuEntry, RealEstateProfile
* Containers (loop with `for...of`, or use `get(i)` and `size()`): ApplicationProfiles, FoodDelivery, Menu, RealEstateProfiles
* Data classes: DailyStatistics, DataPair, Iterator, List, Set
* Utility classes: Console

<h2>More help</h2>

* <a href="../Tutorial.action">Tutorial</a>: builds a full script step by step. You can reset your code to the default there.
* <a href="../Faq.action">FAQ</a>
