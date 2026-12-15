package com.example.recipeapp

import kotlinx.serialization.Serializable
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

/*
This file is the Recipe Class for the main use of the entire app.
It includes the Class itself,
but also functions to load the recipes the app comes with,
and also to write new ones to storage.
 */
@RequiresApi(Build.VERSION_CODES.O)
@Serializable
data class AppRecipe constructor(
    var name: String,
    var images: List<String> = emptyList(),

    var datePublished: String? = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
    var dateChanged: String? = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),

    var tags: List<String> = emptyList(),

    var prepTime: String? = null,
    var cookTime: String? = null,
    var totalTime: String? = null,
    var recipeYield: String? = null,

    var cookbooks: List<String> = emptyList(),

    var stages: List<RecipeStage> = emptyList(),

    var rating: Float = 0f,

    val id: String = UUID.randomUUID().toString(),
) {

}

@Serializable
data class RecipeStage (
    val title: String,
    val ingredients: List<String> = emptyList(),
    val recipeInstruct: List<String> = emptyList(),
    val id: String = UUID.randomUUID().toString(),
){
    fun getIngredAsText(): String{
        var str = ""
        for(ingr in ingredients){
            str += ingr + "\n"
        }
        return str.dropLast(1)
    }

    fun getInstructAsText(): String{
        var str = ""
        for(instr in recipeInstruct){
            str += instr + "\n"
        }
        return str.dropLast(1)
    }
    
}



//Writing a single recipe to disk, doesnt create copies cause of id - rewrites
fun saveRecipe(context: Context, recipe: AppRecipe) {

    val json = Json { prettyPrint = true }

    val folder = File(context.filesDir, "app_recipes")

    if (!folder.exists()) {
        folder.mkdirs()
    }

    val file = File(folder, "${recipe.id}.json")

    file.writeText(json.encodeToString(AppRecipe.serializer(), recipe))
}

//Deletes a single recipe from disk
fun deleteSavedRecipe(context: Context, recipeId: String) {
    val folder = File(context.filesDir, "app_recipes")
    if (folder.exists()) {
        val file = File(folder, "$recipeId.json")
        if (file.exists()) {
            file.delete()
        }
    }
}

//Loads recipes from disk (not assets)
fun loadSavedRecipes(context: Context): List<AppRecipe> {

    val json = Json { ignoreUnknownKeys = true }

    val folder = File(context.filesDir, "app_recipes")

    if (!folder.exists()) return emptyList()

    return folder.listFiles()?.map { file ->
        json.decodeFromString<AppRecipe>(file.readText())
    } ?: emptyList()
}


//Loads appRecipes from assets - dont really have any
fun loadAppRecipes(context: Context): List<AppRecipe> {
    val recipes = mutableListOf<AppRecipe>()

    val files = context.assets.list("app_recipes") ?: return recipes

    val json = Json { ignoreUnknownKeys = true }

    for (file in files) {
        val text = context.assets
            .open("app_recipes/$file")
            .bufferedReader()
            .use { it.readText() }

        val recipe = json.decodeFromString<AppRecipe>(text)
        recipes.add(recipe)
    }

    return recipes
}

fun saveAssetImageToInternalStorage(context: Context, assetName: String) : String? {
    val cleanName = if (assetName.endsWith(".jpg", ignoreCase = true) || assetName.endsWith(".png", ignoreCase = true)) {
        assetName
    } else {
        "$assetName.jpg"
    }

    val assetPath = if (cleanName.startsWith("pictures/")) cleanName else "pictures/$cleanName"

    return try {
        val fileName = "${UUID.randomUUID()}.jpg"

        val destination = File(context.filesDir, "images")

        if (!destination.exists()) {
            destination.mkdirs()
        }

        val imageFile = File(destination, fileName)

        context.assets.open(assetPath).use { input ->
            imageFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }

        fileName
    } catch (_: Exception) {
        null
    }
}

fun addImageFromAssets(context: Context,recipe: AppRecipe){
    val hasValidLocalImage = recipe.images.any { imageName ->
        File(context.filesDir, "images/$imageName").exists()
    }

    if (!hasValidLocalImage) {
        val imageName = saveAssetImageToInternalStorage(context, recipe.name)
        if (imageName != null) {
            recipe.images = listOf(imageName)
        }
    }
}



