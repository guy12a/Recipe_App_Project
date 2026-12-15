package com.example.recipeapp

import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class RecipeRepository {

    //map recipeId -> Recipe
    private val _recipes = MutableStateFlow<Map<String, AppRecipe>>(emptyMap())
    val recipes: StateFlow<Map<String, AppRecipe>> = _recipes.asStateFlow()

    //map bookName -> List of recipeIds
    private val _cookBooks = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val cookBooks = _cookBooks.asStateFlow()

    //map tag -> list of recipeIds
    private val _tagsToRecipes = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val tagsToRecipes = _tagsToRecipes.asStateFlow()


    //get recipes filtered based off filters and then sorted based off of lambda
    fun <T : Comparable<T>> getRecipesSortedFiltered(
        bookName: String,
        tags: Set<String> = emptySet(),
        negTags: Set<String> = emptySet(),
        keyword: String? = null,
        rating: Float? = null,
        selector: (AppRecipe) -> T
    ) : List<Pair<String, AppRecipe>> {

        return getBookRecipesFiltered(bookName,tags,negTags,keyword,rating)
            .sortedBy { (_, recipe) -> selector(recipe) }

    }

    //get recipes filtered based off of tags, negative tags, keyword, and rating
    fun getBookRecipesFiltered(
        bookName: String,
        tags: Set<String> = emptySet(),
        negTags: Set<String> = emptySet(),
        keyword: String? = null,
        rating: Float? = null
    ): List<Pair<String, AppRecipe>> {

        return getBookRecipesAsList(bookName)
            .filter { (_, recipe) ->

                val matchesTags = tags.isEmpty() || tags.all { tag ->
                                recipe.tags.contains(tag)
                            }

                val matchesNegTags = negTags.isEmpty() || negTags.none { tag ->
                    recipe.tags.contains(tag)
                }

                val matchesKeyword =
                    keyword.isNullOrBlank() ||
                            recipe.name.contains(keyword, ignoreCase = true)

                val matchesRating = rating == null || recipe.rating >= rating

                matchesTags && matchesKeyword && matchesRating && matchesNegTags
            }
    }

    //returns a list of recipes, sorted based off of lambda
    //{it.datePublished ?: ""} for String?, {it.name} for name...
    fun <T : Comparable<T>> getBookRecipesSorted(
            bookName: String,
            selector: (AppRecipe) -> T
    ) : List<Pair<String, AppRecipe>> {

        return getBookRecipesAsList(bookName)
            .sortedBy { (_, recipe) -> selector(recipe) }

    }

    //returns list of recipeName and AppRecipe, based on book
    //Used for a specific cookbook
    fun getBookRecipesAsList(bookName: String) : List<Pair<String, AppRecipe>>{
        val recipesInBook = mutableListOf<Pair<String, AppRecipe>>()
        if(bookName == allRecipesName){
            for(entry in recipes.value.entries){
                recipesInBook.add(entry.value.name to entry.value)
            }
        }
        else if(cookBooks.value.containsKey(bookName)){
            val recIds = cookBooks.value[bookName] ?: emptyList()
            for(recId in recIds) {
                val rec = recipes.value[recId]
                if (rec != null) {
                    recipesInBook.add(rec.name to rec)
                }
            }
        }
        return recipesInBook
    }

    //returns a list of cookBook name, and first recipe
    //Used for home page
    fun getCookBooksList() : List<Pair<String, AppRecipe>> {
        val list = mutableListOf<Pair<String, AppRecipe>>()
        var flag = false

        for(book in cookBooks.value.keys){
            val recIds = cookBooks.value[book] ?: emptyList()
            val firstRec = recIds.firstNotNullOfOrNull { recipes.value[it] }
            if(firstRec == null) {
                list.add(book to exampleRec())
            } else {
                list.add(book to firstRec)
                if(!flag){
                    flag = true
                    list.add(allRecipesName to firstRec)
                }
            }
        }
        if(!flag) {
            val firstAny = recipes.value.values.firstOrNull() ?: exampleRec()
            list.add(allRecipesName to firstAny)
        }
        return list
    }

    fun getRecipe(recipeId: String): AppRecipe{
        val rec = recipes.value[recipeId]
        if(rec == null)
            return exampleRec()
        return rec
    }

    //loads already formatted appRecipe JSONs from memory, ID based
    fun loadRecipes(context: Context){
        val recps = loadSavedRecipes(context)

        val recipes = _recipes.value.toMutableMap()
        val cookBooks = _cookBooks.value
            .mapValues { it.value.toMutableList() }
            .toMutableMap()
        val tagsToRecipes = _tagsToRecipes.value
            .mapValues { it.value.toMutableList() }
            .toMutableMap()

        for (recipe in recps){
            recipes[recipe.id] = recipe
            if(recipe.cookbooks.isEmpty()) cookBooks.getOrPut(toSortName){mutableListOf()}.add(recipe.id)
            for(book in recipe.cookbooks){
                cookBooks.getOrPut(book){mutableListOf()}.add(recipe.id)
            }
            for(tag in recipe.tags){
                tagsToRecipes.getOrPut(tag){mutableListOf()}.add(recipe.id)
            }
        }

        _recipes.value = recipes
        _cookBooks.value = cookBooks
        _tagsToRecipes.value = tagsToRecipes
    }

    //========================== Getting Books ==========================

    fun getCookbooks():List<String>{
        return cookBooks.value.keys.toList().sorted()
    }

    fun getCookbooksWithout(recipe: AppRecipe): List<String>{
        return getCookbooks().filter { book -> book !in recipe.cookbooks && book!=toSortName}
    }

    //========================== Getting Tags ==========================

    //returns all tags sorted alphabetically
    fun getTags(): List<String>{
        return tagsToRecipes.value.keys.toList().sorted()
    }

    //returns all tags not contained in recipe
    fun getTagsWithout(recipe: AppRecipe) :List<String>{
        return getTags().filter {tag -> tag !in recipe.tags}
    }

    //========================== Handling Umami ==========================

    fun addUmamiRecipe(context: Context, cookBook: String, jsonString: String): String? {
        return try {
            val json = Json { ignoreUnknownKeys = true }
            val umamiRecipe = json.decodeFromString<UmamiRecipe>(jsonString)
            val appRecipe = umamiToApp(umamiRecipe)

            val books = appRecipe.cookbooks.toMutableList()
            if (cookBook != allRecipesName && cookBook != toSortName && !books.contains(cookBook)) {
                books.add(cookBook)
            }
            appRecipe.cookbooks = books

            addImageFromAssets(context, appRecipe)

            val recipes = _recipes.value.toMutableMap()
            val cookBooksMap = _cookBooks.value
                .mapValues { it.value.toMutableList() }
                .toMutableMap()
            val tagsToRecipesMap = _tagsToRecipes.value
                .mapValues { it.value.toMutableList() }
                .toMutableMap()

            recipes[appRecipe.id] = appRecipe

            if (appRecipe.cookbooks.isEmpty()) {
                cookBooksMap.getOrPut(toSortName) { mutableListOf() }.add(appRecipe.id)
            }
            for (b in appRecipe.cookbooks) {
                val list = cookBooksMap.getOrPut(b) { mutableListOf() }
                if (!list.contains(appRecipe.id)) {
                    list.add(appRecipe.id)
                }
            }
            for (t in appRecipe.tags) {
                val list = tagsToRecipesMap.getOrPut(t) { mutableListOf() }
                if (!list.contains(appRecipe.id)) {
                    list.add(appRecipe.id)
                }
            }

            _recipes.value = recipes
            _cookBooks.value = cookBooksMap
            _tagsToRecipes.value = tagsToRecipesMap

            saveRecipe(context, appRecipe)

            val remoteUrl = umamiRecipe.image.firstOrNull {
                it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
            }
            if (remoteUrl != null) {
                CoroutineScope(Dispatchers.IO).launch {
                    val downloadedFileName = downloadImageFromUrl(context, remoteUrl)
                    if (downloadedFileName != null) {
                        val currentRecipe = _recipes.value[appRecipe.id]
                        if (currentRecipe != null) {
                            val updatedRecipe = currentRecipe.copy(images = listOf(downloadedFileName))
                            updateRecipe(context, updatedRecipe)
                        }
                    }
                }
            }

            appRecipe.id
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun downloadImageFromUrl(context: Context, urlString: String): String? {
        return try {
            val url = URL(urlString)
            val connection = url.openConnection() as HttpURLConnection
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", "Mozilla/5.0")
            connection.connect()

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val fileName = "${UUID.randomUUID()}.jpg"
                val destination = File(context.filesDir, "images")
                if (!destination.exists()) {
                    destination.mkdirs()
                }
                val imageFile = File(destination, fileName)

                connection.inputStream.use { input ->
                    imageFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                fileName
            } else {
                null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    //========================== Updating SearchUtils ==========================

    //rewrite and update a recipe in searchutils based off a copy
    //and rewrite to disk
    fun updateRecipe(context: Context,recipe: AppRecipe){
        //Get copies of the maps
        val recipes = _recipes.value.toMutableMap()
        val cookBooks = _cookBooks.value
            .mapValues { it.value.toMutableList() }
            .toMutableMap()
        val tagsToRecipes = _tagsToRecipes.value
            .mapValues { it.value.toMutableList() }
            .toMutableMap()

        val oldRecipe = recipes[recipe.id]

        //compare and update it in all the maps
        if (oldRecipe != null) {
            if(oldRecipe.tags != recipe.tags){
                //remove recipe from all tags
                for(tag in oldRecipe.tags){
                    tagsToRecipes[tag]?.remove(oldRecipe.id)

                    if (tagsToRecipes[tag]?.isEmpty() == true) {
                        tagsToRecipes.remove(tag)
                    }
                }

                //add it back to all tags
                for (tag in recipe.tags) {
                    val list = tagsToRecipes.getOrPut(tag) { mutableListOf() }
                    if (!list.contains(recipe.id)) {
                        list.add(recipe.id)
                    }
                }
            }
            if(oldRecipe.cookbooks != recipe.cookbooks){
                cookBooks[toSortName]?.remove(oldRecipe.id)
                if(cookBooks[toSortName]?.isEmpty()==true) cookBooks.remove(toSortName)

                for(book in oldRecipe.cookbooks){
                    cookBooks[book]?.remove(oldRecipe.id)

                    /*
                    if (cookBooks[book]?.isEmpty() == true) {
                        cookBooks.remove(book)
                    }
                     */
                }

                if(recipe.cookbooks.isEmpty()) cookBooks.getOrPut(toSortName){mutableListOf()}.add(recipe.id)
                for (book in recipe.cookbooks) {
                    val list = cookBooks.getOrPut(book) { mutableListOf() }
                    if (!list.contains(recipe.id)) {
                        list.add(recipe.id)
                    }
                }
            }
        }

        //update maps
        recipes[recipe.id]=recipe
        _recipes.value = recipes
        _cookBooks.value = cookBooks
        _tagsToRecipes.value = tagsToRecipes

        saveRecipe(context,recipe)
    }

    fun deleteRecipe(context: Context, recipeId: String) {
        val recipes = _recipes.value.toMutableMap()
        val cookBooks = _cookBooks.value
            .mapValues { it.value.toMutableList() }
            .toMutableMap()
        val tagsToRecipes = _tagsToRecipes.value
            .mapValues { it.value.toMutableList() }
            .toMutableMap()

        recipes.remove(recipeId)

        for ((_, bookRecipes) in cookBooks) {
            bookRecipes.remove(recipeId)
        }

        for ((_, tagRecipes) in tagsToRecipes) {
            tagRecipes.remove(recipeId)
        }
        tagsToRecipes.entries.removeIf { it.value.isEmpty() }

        _recipes.value = recipes
        _cookBooks.value = cookBooks
        _tagsToRecipes.value = tagsToRecipes

        deleteSavedRecipe(context, recipeId)
    }

    //Changes a tag name and updates all recipes with the tag
    fun renameTag(context: Context, oldTag: String, newTag: String) {
        if (oldTag == newTag || newTag.isBlank()) return

        val recipes = _recipes.value.toMutableMap()
        val tagsToRecipes = _tagsToRecipes.value
            .mapValues { it.value.toMutableList() }
            .toMutableMap()

        // Remove oldTag entry from tagsToRecipes map
        val recipeIds = tagsToRecipes.remove(oldTag) ?: emptyList()
        val affectedRecipeIds = (recipeIds + recipes.filter { (_, rec) -> rec.tags.any { it.equals(oldTag, ignoreCase = true) } }.keys).toSet()

        for (recipeId in affectedRecipeIds) {
            val recipe = recipes[recipeId] ?: continue
            val updatedTags = recipe.tags.map { if (it.equals(oldTag, ignoreCase = true)) newTag else it }.distinct()
            val updatedRecipe = recipe.copy(tags = updatedTags)

            recipes[recipeId] = updatedRecipe
            saveRecipe(context, updatedRecipe)
        }

        // Update tagsToRecipes map for newTag
        val newTagList = tagsToRecipes.getOrPut(newTag) { mutableListOf() }
        for (recipeId in affectedRecipeIds) {
            if (!newTagList.contains(recipeId)) {
                newTagList.add(recipeId)
            }
        }

        _recipes.value = recipes
        _tagsToRecipes.value = tagsToRecipes
    }

    fun createNewRecipe(context: Context, cookBook: String, newName: String) : String {
        val recipes = _recipes.value.toMutableMap()
        val cookBooks = _cookBooks.value
            .mapValues { it.value.toMutableList() }
            .toMutableMap()

        val newRecipe = AppRecipe(newName, cookbooks = listOf(cookBook))

        recipes[newRecipe.id] = newRecipe

        val list = cookBooks.getOrPut(cookBook) { mutableListOf() }
        if (!list.contains(newRecipe.id)) {
            list.add(newRecipe.id)
        }

        _recipes.value = recipes
        _cookBooks.value = cookBooks

        saveRecipe(context,newRecipe)
        return newRecipe.id
    }

    fun createNewBook(newCookBook : String){
        val cookBooks = _cookBooks.value
            .mapValues { it.value.toMutableList() }
            .toMutableMap()

        cookBooks.getOrPut(newCookBook) {mutableListOf()}

        _cookBooks.value = cookBooks
    }

    fun renameCookbook(context: Context, oldName: String, newName: String) {
        if (oldName == newName || newName.isBlank() || oldName == allRecipesName || oldName == toSortName || newName == allRecipesName || newName == toSortName) return

        val recipes = _recipes.value.toMutableMap()
        val cookBooks = _cookBooks.value
            .mapValues { it.value.toMutableList() }
            .toMutableMap()

        val bookRecipes = cookBooks.remove(oldName) ?: mutableListOf()
        val targetList = cookBooks.getOrPut(newName) { mutableListOf() }
        for (recId in bookRecipes) {
            if (!targetList.contains(recId)) {
                targetList.add(recId)
            }
        }

        for ((recipeId, recipe) in recipes) {
            if (recipe.cookbooks.contains(oldName)) {
                val updatedCookbooks = recipe.cookbooks.map { if (it == oldName) newName else it }.distinct()
                val updatedRecipe = recipe.copy(cookbooks = updatedCookbooks)
                recipes[recipeId] = updatedRecipe

                saveRecipe(context, updatedRecipe)
            }
        }

        _recipes.value = recipes
        _cookBooks.value = cookBooks
    }

    fun deleteCookbook(context: Context, bookName: String) {
        if (bookName == allRecipesName || bookName == toSortName) return

        val recipes = _recipes.value.toMutableMap()
        val cookBooks = _cookBooks.value
            .mapValues { it.value.toMutableList() }
            .toMutableMap()

        cookBooks.remove(bookName)

        val unsortedList = cookBooks.getOrPut(toSortName) { mutableListOf() }

        for ((recipeId, recipe) in recipes) {
            if (recipe.cookbooks.contains(bookName)) {
                val updatedCookbooks = recipe.cookbooks.filter { it != bookName }
                val updatedRecipe = recipe.copy(cookbooks = updatedCookbooks)
                recipes[recipeId] = updatedRecipe

                if (updatedCookbooks.isEmpty()) {
                    if (!unsortedList.contains(recipeId)) {
                        unsortedList.add(recipeId)
                    }
                }

                saveRecipe(context, updatedRecipe)
            }
        }

        if (unsortedList.isEmpty()) {
            cookBooks.remove(toSortName)
        }

        _recipes.value = recipes
        _cookBooks.value = cookBooks
    }

    fun addToBookByTags(cookbook: String, tagsToAdd: List<String>, context: Context){
        val recipes = _recipes.value.toMutableMap()
        val cookBooks = _cookBooks.value
            .mapValues { it.value.toMutableList() }
            .toMutableMap()

        val recipeIds = mutableSetOf<String>()
        for (tag in tagsToAdd) {
            tagsToRecipes.value[tag]?.let { recipeIds.addAll(it) }
        }

        val updatedBook = cookBooks.getOrPut(cookbook) { mutableListOf() }

        for(recipeId in recipeIds){
            val recipe = recipes[recipeId]
            if(recipe != null && !recipe.cookbooks.contains(cookbook)) {
                val updatedRecipe = recipe.copy(
                    cookbooks = recipe.cookbooks + cookbook
                )
                recipes[recipeId] = updatedRecipe
                updatedBook.add(recipeId)
                saveRecipe(context,updatedRecipe)
            }
        }

        _recipes.value = recipes
        _cookBooks.value = cookBooks
    }

    fun saveImageToInternalStorage(context: Context, imageUri: Uri) : String {
        val fileName = "${UUID.randomUUID()}.jpg"

        val destination = File(context.filesDir, "images")

        if (!destination.exists()) {
            destination.mkdirs()
        }

        val imageFile = File(destination, fileName)

        context.contentResolver.openInputStream(imageUri)?.use { input ->
            imageFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }

        return fileName
    }

    companion object {
        val allRecipesName = "All Recipes"
        val homeName = "Home"
        val toSortName = "Unsorted Recipes"
        fun exampleRec(): AppRecipe{
            val lst = mutableListOf<String>()
            lst.add("https://www.umami.recipes/api/image/recipes/02WXpK1Tqiz7nDxmwwjY/images/5p3FPEt7vJ8mEK3FpSBQZc?w=2048&q=75")
            val tags = mutableListOf<String>()
            tags.add("chocolate")
            tags.add("chocolate")
            tags.add("chocolate")
            tags.add("chocolate")
            val ingred = mutableListOf<String>()
            ingred.add("flour")
            ingred.add("water")
            val instruct = mutableListOf<String>()
            instruct.add("mix")
            instruct.add("bake")

            val stages = mutableListOf<RecipeStage>()
            stages.add(RecipeStage("Prep",ingred,instruct))
            //stages.add(RecipeStage("Bake", ingredients = emptyList(),emptyList()))

            return AppRecipe("30 min Choclate Chip Cookies",
                lst,
                "2023-10-06T14:21:57.559Z",
                "2023-10-06T14:21:57.559Z",tags, stages=emptyList(),
                cookbooks = mutableListOf("Sweets & Desserts"))
        }
    }
}

class StyleUtils{
    companion object {
        val bigTitle = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Bold)
        val smallTitle = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold)
        val backButtonTitle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold)
        val regularText = TextStyle(fontSize = 16.sp)
        val tagText = TextStyle(fontSize = 15.sp)

        val cardText = TextStyle(color = Color.Black, fontSize = 15.sp, textAlign = TextAlign.Center)
    }
}




