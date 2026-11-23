package com.example.cookbook.data.local

/** The ordered ingredient and step texts of one recipe, as [RecipeDao.linesFor] reads them. */
data class RecipeLines(val ingredients: List<String>, val steps: List<String>)
