package com.example.recipeapp

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import coil3.compose.AsyncImage
import com.example.recipeapp.ui.theme.RecipeAppTheme
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CookbookPageLayout(
    recipeRepository : RecipeRepository,
    recipes:List<Pair<String, AppRecipe>>,
    name:String?,
    modifier: Modifier = Modifier,
    navController: NavController,
    setTopBarActions: (@Composable RowScope.() -> Unit) -> Unit
){
    val context = LocalContext.current

    //Recipe book - controls if top bar dropdown is open
    var openTopDropDownBook by remember { mutableStateOf (false) }

    var openAddRecipeDialog by remember { mutableStateOf (false) }
    var openAddBookDialog by remember { mutableStateOf (false) }
    var openEditBookNameDialog by remember { mutableStateOf (false) }
    var openDeleteBookDialog by remember { mutableStateOf (false) }

    //controls the editing of recipe name
    var openBulkAddSheet by remember { mutableStateOf (false) }
    val bulkSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, { newValue ->
        newValue != SheetValue.Hidden
    })

    //If homepage
    if(name==null){
        LaunchedEffect(RecipeRepository.homeName){
            setTopBarActions({
                IconButton(onClick = { /* do something */ }) {
                    Icon(painter = painterResource(R.drawable.outline_more_vert_24), contentDescription = "More")
                }
            })
        }
    } //else if its a cookbook
    else{
        LaunchedEffect(name) {
            setTopBarActions({
                if (name != RecipeRepository.allRecipesName && name != RecipeRepository.toSortName) {
                    IconButton(onClick = { openBulkAddSheet=true}) {
                        Icon(
                            painter = painterResource(R.drawable.baseline_add_24),
                            contentDescription = "bulk add by tag"
                        )
                    }
                    Box{
                        IconButton(onClick = { openTopDropDownBook=true }) {
                            Icon(painter = painterResource(R.drawable.outline_more_vert_24), contentDescription = "More")
                        }
                        TopBarDropDownBook(
                            openTopDropDownBook,
                            {openTopDropDownBook=false},
                            {
                                openTopDropDownBook=false
                                openEditBookNameDialog=true
                            },
                            {
                                openTopDropDownBook=false
                                openDeleteBookDialog=true
                            }
                        )
                    }
                }
            })
        }
    }

    //val painter = painterResource(R.drawable.placeholder)
    //columns = GridCells.Adaptive(minSize = 128.dp)
    LazyVerticalGrid(
        GridCells.Adaptive(minSize = 100.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp))
    {
        item (span = { GridItemSpan(maxCurrentLineSpan) }){
            var title = name
            if(name!=null) title+= " - " + recipes.size + " recipes"
            else title = RecipeRepository.homeName
            Text(title, style = StyleUtils.bigTitle)
        }
        //if home page
        if(name==null){
            item{
                AddRecipeOrBookCard(name,{openAddBookDialog=true}, "add new book","Add New Cookbook")
            }
            items(recipes) { (cardName, recipe) ->
                RecipeCard(
                    recipe,
                    cardName,
                    {
                        navController.navigate(
                            CookbookPageNav(cardName)
                        )
                    }
                )
            }
        }
        //if any cookbook besides all recipes
        else if(name!= RecipeRepository.allRecipesName){
            item{
                AddRecipeOrBookCard(name,{openAddRecipeDialog=true},"add new recipe","Add New Recipe")
            }
            if(recipes.isEmpty()){
                item{
                    AddRecipeOrBookCard(name,
                        { openBulkAddSheet = true },
                        "bulk add by tag",
                        "Add Many Recipes by Tag"
                    )
                }
            }
            items(recipes) { (cardName, recipe) ->
                RecipeCard(recipe,
                    cardName,
                    {navController.navigate(
                        RecipePageNav(recipe.id,name)
                    )})
            }
        }
        //all recipes book
        else{
            items(recipes) { (cardName, recipe) ->
                RecipeCard(recipe,
                    cardName,
                    {navController.navigate(
                        RecipePageNav(recipe.id,name)
                    )})
            }
        }
    }

    if(openAddRecipeDialog && name!=null){
        CreateRecipeOrBookDialog(
            bookName = name,
            onCreate = { newRecipeName -> navController.navigate(
                RecipePageNav(recipeRepository.createNewRecipe(context,name,newRecipeName),name)) },
            onDismiss = {openAddRecipeDialog=false},
            onImportUmami = { jsonString ->
                val recipeId = recipeRepository.addUmamiRecipe(context, name, jsonString)
                if (recipeId != null) {
                    navController.navigate(RecipePageNav(recipeId, name))
                } else {
                    Toast.makeText(context, "Failed to parse Umami JSON recipe", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    if(openAddBookDialog){
        CreateRecipeOrBookDialog(
            bookName = null,
            onCreate = {newBookName ->
                recipeRepository.createNewBook(newBookName)
                navController.navigate(CookbookPageNav(newBookName)) },
            onDismiss = {openAddBookDialog=false}
        )
    }

    if(openBulkAddSheet && name!=null){
        ModalBottomSheet(
            onDismissRequest = { openBulkAddSheet = false },
            sheetState = bulkSheetState
        ){
            BulkAddTagSheet(recipeRepository.getTags(),
                { openBulkAddSheet=false },
                { addedTags -> recipeRepository.addToBookByTags(name,addedTags,context) })
        }
    }

    if(openDeleteBookDialog && name!=null){
        DeleteCookbookAlert(
            onDismissRequest = { openDeleteBookDialog = false },
            onConfirmation = {
                openDeleteBookDialog = false
                recipeRepository.deleteCookbook(context, name)
                navController.popBackStack()
            }
        )
    }

    if(openEditBookNameDialog && name!=null){
        EditCookbookDialog(
            currentName = name,
            onConfirm = { newBookName ->
                openEditBookNameDialog = false
                recipeRepository.renameCookbook(context, name, newBookName)
                navController.popBackStack()
                navController.navigate(CookbookPageNav(newBookName))
            },
            onDismiss = { openEditBookNameDialog = false }
        )
    }
}

@Composable
fun CreateRecipeOrBookDialog(
    bookName: String?,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
    onImportUmami: ((String) -> Unit)? = null
){
    val context = LocalContext.current
    val textFieldState = rememberTextFieldState()
    val textFieldInput = textFieldState.text.toString()

    val isCreatingBook = (bookName == null)
    var text1 = if (isCreatingBook) "Create a Cookbook" else "Create a New Recipe"
    var text2 = if (isCreatingBook) "Enter the new cookbook's name" else "Enter the new recipe's name"
    var text3 = if (isCreatingBook) "Create Cookbook" else "Create Recipe"

    /*
    var sampleMenuExpanded by remember { mutableStateOf(false) }
    val sampleFiles = remember {
        try {
            context.assets.list("umami_recipes")?.toList()?.sorted() ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }
     */

    //launches the file picker for the Umami json
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            try {
                val jsonString = context.contentResolver.openInputStream(it)
                    ?.bufferedReader()
                    ?.use { reader -> reader.readText() }
                if (!jsonString.isNullOrEmpty()) {
                    onDismiss()
                    onImportUmami?.invoke(jsonString)
                } else {
                    Toast.makeText(context, "Selected file is empty", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Error reading JSON file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    //Dialog Showing the add recipe/book
    Dialog(onDismissRequest = { onDismiss() }) {
        Card(
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(
                Modifier.padding(10.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                //Title and cancel button
                Row(verticalAlignment = Alignment.CenterVertically)
                {
                    Text(text1, modifier=Modifier.weight(1f),style = StyleUtils.smallTitle)
                    Button(onClick = {onDismiss()}) { Text("Cancel") }
                }

                //Input text
                Spacer(modifier = Modifier.height(2.dp))
                OutlinedTextField(
                    state = textFieldState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    placeholder = { Text(text2) },
                    modifier = Modifier.fillMaxWidth()
                )

                //Save the recipe or book button
                Button(
                    onClick = {
                        if (textFieldInput.isNotBlank()) {
                            onDismiss()
                            onCreate(textFieldInput)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = textFieldInput.isNotBlank()
                ) {
                    Text(text3)
                }

                //If creating a recipe - option to pick Umami json file
                if (!isCreatingBook && onImportUmami != null) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Or Add from Umami JSON File", style = MaterialTheme.typography.titleMedium)

                    OutlinedButton(
                        onClick = { filePickerLauncher.launch("*/*") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Select JSON File from Storage")
                    }

                    /*
                    if (sampleFiles.isNotEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { sampleMenuExpanded = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "Select Sample Umami Recipe",
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    painter = painterResource(R.drawable.outline_arrow_drop_down_24),
                                    contentDescription = "Dropdown"
                                )
                            }
                            DropdownMenu(
                                expanded = sampleMenuExpanded,
                                onDismissRequest = { sampleMenuExpanded = false },
                                modifier = Modifier.height(250.dp)
                            ) {
                                sampleFiles.forEach { fileName ->
                                    val displayName = fileName.removeSuffix(".json")
                                    DropdownMenuItem(
                                        text = { Text(displayName) },
                                        onClick = {
                                            sampleMenuExpanded = false
                                            try {
                                                val jsonString = context.assets
                                                    .open("umami_recipes/$fileName")
                                                    .bufferedReader()
                                                    .use { it.readText() }
                                                onDismiss()
                                                onImportUmami.invoke(jsonString)
                                            } catch (e: Exception) {
                                                Toast.makeText(context, "Error loading sample recipe", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                     */
                }
            }
        }
    }
}

@Composable
fun BulkAddTagSheet(
    tags: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
){
    val textFieldState = rememberTextFieldState()
    val query = textFieldState.text.toString()

    var addedTags by remember { mutableStateOf<List<String>>(emptyList()) }
    val remainingTags = tags.filter { tag ->
        tag !in addedTags &&
                tag.contains(query, ignoreCase = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(5.dp))
    {
        Row() {
            Text("Add Recipes by Tag", modifier = Modifier.weight(1f), style = StyleUtils.bigTitle)
            Button(onClick = {
                onSave(addedTags)
                onDismiss()
            }) {
                Text("Save")
            }
            Button(onClick = { onDismiss() }) {
                Text("Cancel")
            }
        }


        OutlinedTextField(
            state = textFieldState,
            lineLimits = TextFieldLineLimits.SingleLine,
            placeholder = { Text("Search tags to add") },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text("Tags added to book",modifier = Modifier)
        FlowRow(modifier= Modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            for (tag in addedTags){
                Card(shape = RoundedCornerShape(15.dp), modifier = Modifier.clickable(onClick = {
                    addedTags -= tag
                })){
                    Text(tag,Modifier.padding(9.dp,4.dp),style = StyleUtils.tagText)
                }
            }
        }

        Spacer(modifier = Modifier.height(15.dp))
        Text("All remaining tags",modifier = Modifier)
        FlowRow(modifier= Modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            for (tag in remainingTags){
                Card(shape = RoundedCornerShape(15.dp),
                    modifier = Modifier.clickable(onClick = {
                        addedTags += tag
                    }))
                {
                    Text(tag,Modifier.padding(9.dp,4.dp),style = StyleUtils.tagText)
                }
            }
        }
    }
}

@Composable
fun TopBarDropDownBook(
    isExpanded: Boolean,
    onDismiss: () -> Unit,
    onEditBookName: () -> Unit,
    onDeleteBook: () -> Unit,
){
    DropdownMenu(
        expanded = isExpanded,
        onDismissRequest = { onDismiss() },
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 8.dp,
        shadowElevation = 8.dp
    )
    {
        DropdownMenuItem(
            text = { Text("Edit cookbook name") },
            onClick = { onEditBookName() }
        )
        DropdownMenuItem(
            text = { Text("Delete this cookbook") },
            onClick = { onDeleteBook() }
        )
    }
}

@Composable
fun EditCookbookDialog(
    currentName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
){
    val textFieldState = rememberTextFieldState(initialText = currentName)
    val textFieldInput = textFieldState.text.toString()

    Dialog(onDismissRequest = { onDismiss() }) {
        Card(
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(
                Modifier.padding(10.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                //Title and cancel button
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Edit Cookbook Name", modifier = Modifier.weight(1f), style = StyleUtils.smallTitle)
                    Button(onClick = { onDismiss() }) { Text("Cancel") }
                }

                //Input text
                Spacer(modifier = Modifier.height(2.dp))
                OutlinedTextField(
                    state = textFieldState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    placeholder = { Text("Enter cookbook name") },
                    modifier = Modifier.fillMaxWidth()
                )

                //Save button
                Button(
                    onClick = {
                        if (textFieldInput.isNotBlank()) {
                            onDismiss()
                            onConfirm(textFieldInput.trim())
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = textFieldInput.isNotBlank() && textFieldInput.trim() != currentName
                ) {
                    Text("Save")
                }
            }
        }
    }
}

@Composable
fun DeleteCookbookAlert(
    onDismissRequest: () -> Unit,
    onConfirmation: () -> Unit,
) {
    AlertDialog(
        icon = { Icon(painter = painterResource(R.drawable.outline_delete_24), contentDescription = "Delete Cookbook") },
        title = { Text(text = "Delete Cookbook") },
        text = { Text(text = "Are you sure you would like to delete this cookbook?") },
        onDismissRequest = {
            onDismissRequest()
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirmation()
                }
            ) {
                Text("Confirm")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onDismissRequest()
                }
            ) {
                Text("Dismiss")
            }
        }
    )
}

//========================== Recipes and Book Elements ==========================

@Composable
fun AddRecipeOrBookCard(bookName : String?, onClick: () -> Unit, buttonDesc : String, buttonBottomText: String){
    Column(
        modifier = Modifier
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Card(
            Modifier.aspectRatio(1.2f),
            elevation = CardDefaults.cardElevation(5.dp),
            shape = RoundedCornerShape(15.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
            border = BorderStroke(1.dp, Color.Black),
        ) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(painter = painterResource(R.drawable.baseline_add_24), contentDescription = buttonDesc)
            }
        }
        Text(buttonBottomText,Modifier.padding(2.dp),style = StyleUtils.cardText, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

//Image + Recipe Name for the cookbook page
//Or image + cookbook name for the all books page
@Composable
fun RecipeCard (recipe: AppRecipe,
                cardTxt : String,
                onClick: () -> Unit
){
    val context = LocalContext.current
    val name = recipe.name

    Column(
        modifier = Modifier
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        //aspect ratio - 1< means more squat, 1>means more thin
        Card( Modifier.aspectRatio(1.2f),
            elevation = CardDefaults.cardElevation(5.dp),
            shape = RoundedCornerShape(15.dp)) {
            AsyncImage(
                model = recipe.images.firstOrNull()?.let {
                    File(context.filesDir, "images/$it")
                },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                placeholder = painterResource(R.drawable.placeholder)
            )
        }
        Text(cardTxt,Modifier.padding(2.dp),style = StyleUtils.cardText, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

//========================== General ==========================

//Main entry point to cookbook or homepage
@Composable
fun CookbookPage(recipeRepository : RecipeRepository,
                 name: String?,
                 modifier: Modifier = Modifier,
                 navController: NavController,
                 setTopBarActions: (@Composable RowScope.() -> Unit) -> Unit)
{
    //creates a viewmodel, that works as a safe
    val viewModel: CookbookViewModel = viewModel(
        factory = BookViewModelFactory(recipeRepository, name)
    )
    val currentBook by viewModel.recipes.collectAsState()
    val list = currentBook ?: return

    CookbookPageLayout(recipeRepository,list,name,modifier,navController,setTopBarActions)
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(showBackground = true, showSystemUi = true)
//@Preview(device = Devices.PIXEL_TABLET, showSystemUi = true)
@Composable
fun CookBookPagePreview() {
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())

    //CreateRecipeDialog({},{})
    //BulkAddTagSheet(listOf("Chocolate","Chicken"),{},{})


    RecipeAppTheme {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    title = {Text("Hey")},
                    navigationIcon = {
                        Row(modifier = Modifier, verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { /* do something */ }) {
                                Icon(painter = painterResource(R.drawable.baseline_arrow_back_ios_24), contentDescription = "")
                            }
                            Text("Home",style= StyleUtils.backButtonTitle)
                        }

                    },
                    actions = {},
                    scrollBehavior = scrollBehavior
                )
            }
        ) { innerPadding ->
            var list = mutableListOf<Pair<String, AppRecipe>>()
            list.add("Sweets" to RecipeRepository.exampleRec())
            list.add("Sweet" to RecipeRepository.exampleRec())
            list.add("Swes" to RecipeRepository.exampleRec())
            CookbookPageLayout(RecipeRepository(), list,"Hey", Modifier.padding(innerPadding), navController = rememberNavController(), {})

            //RecipePageLayout(SearchUtils.exampleRec(),Modifier.padding(innerPadding),navController = rememberNavController(),"Back")
        }
    }


}






