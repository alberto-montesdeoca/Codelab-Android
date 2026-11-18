# Code simplicity review: cookbook stats

Core purpose: expose total, favourite count and average minutes as a Flow, and map isFavourite into the domain Recipe.

Findings
- Suggestion: Recipe.isFavourite has a default (= false) that nothing needs; the sole production caller (toDomain) passes it, sampleRecipe passes it. Remove default so a forgotten mapping fails at compile time.
- Suggestion: the failure-propagation test duplicates what Flow.map already guarantees and uses a hand-rolled try/catch; test the use case's own logic only (or use assertFailsWith).
- Suggestion: average expression `sumOf { it.totalMinutes.toLong() }.toDouble() / recipes.size` is verbose; `recipes.map { it.totalMinutes }.average()` returns NaN for empty, so the empty branch stays; `sumOf { it.totalMinutes.toDouble() }` is simpler.
- Suggestion: the use case has no caller yet (YAGNI); it only wraps one repository flow with a map. Acceptable if a ViewModel is planned in the same change; otherwise defer.
