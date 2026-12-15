package com.example.recipeapp

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import coil3.compose.AsyncImage
import com.example.recipeapp.ui.theme.RecipeAppTheme
import com.gowtham.ratingbar.RatingBar
import kotlinx.coroutines.launch
import java.io.File

//https://github.com/a914-gowtham/compose-ratingbar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipePageLayout(recipeRepository : RecipeRepository,
                     originalRecipe : AppRecipe,
                     modifier: Modifier = Modifier,
                     navController: NavController,
                     from:String,
                     setTopBarActions: (@Composable RowScope.() -> Unit) -> Unit
) {
    val context = LocalContext.current

    //creates a viewmodel, that works as a safe
    val viewModel: RecipeViewModel = viewModel(
        factory = RecipeViewModelFactory(recipeRepository, originalRecipe.id)
    )
    val currentRecipe by viewModel.recipe.collectAsState()
    val recipe = currentRecipe ?: return

    //controls the editing of recipe name
    var openNameSheet by remember { mutableStateOf (false) }
    val nameSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true){ newValue ->
        newValue != SheetValue.Hidden
    }

    //controls if top bar dropdown is open
    var openTopDropDown by remember { mutableStateOf (false) }

    //controls editing recipe book
    var openEditBooksSheet by remember { mutableStateOf (false) }
    val editBooksSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true) { newValue ->
        newValue != SheetValue.Hidden
    }

    //controls delete recipe alert
    var openDeleteDialog by remember { mutableStateOf(false) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let {
            viewModel.addImage(context, it)
        }
    }

    //controls the top bar actions
    LaunchedEffect(originalRecipe.id) {
        setTopBarActions({
            IconButton(onClick = { openNameSheet=true }) {
                Icon(painter = painterResource(R.drawable.baseline_edit_24), contentDescription = "Edit")
            }
            Box{
                IconButton(onClick = { openTopDropDown=true }) {
                    Icon(painter = painterResource(R.drawable.outline_more_vert_24), contentDescription = "More")
                }
                TopBarDropDown(
                    openTopDropDown,
                    {openTopDropDown=false},
                    {
                        openEditBooksSheet=true
                        openTopDropDown=false
                    },
                    {
                        imagePickerLauncher.launch(
                            PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                        openTopDropDown=false
                    },
                    {
                        openDeleteDialog=true
                        openTopDropDown=false
                    }
                )
            }
        })
    }
    
    //controls the adding of tags using bottom sheet
    var openTagSheet by remember { mutableStateOf (false) }
    val tagSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, { newValue ->
        newValue != SheetValue.Hidden
    })

    //controls the editing of tags using bottom sheet
    var editTag by remember { mutableStateOf<String?>(null) }
    val editTagSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, { newValue ->
        newValue != SheetValue.Hidden
    })

    //controls which tag has its expanded box opened - for removing tags and the like
    var openTagBox by remember { mutableStateOf<String?>(null) }

    //controls the editing of a stage info
    var editStage by remember { mutableStateOf<RecipeStage?>(null) }
    val editingStageSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true,{ newValue ->
        newValue != SheetValue.Hidden
    })

    //remove stage alert
    var removedStage by remember { mutableStateOf<RecipeStage?>(null) }


    Column(
        modifier
            .fillMaxSize()
            .padding(14.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(5.dp))
    {
        //Recipe Title
        Text(recipe.name, style = StyleUtils.bigTitle)

        //Star Rating
        var rating: Float by remember { mutableStateOf(recipe.rating) }
        Row(modifier = Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.Start) {
            RatingBar(value = rating, onValueChange = {rating = it}, onRatingChanged = {viewModel.editRating(context,rating)})
        }

        //Tags Bar
        FlowRow(modifier= Modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            for (tag in recipe.tags){
                TagAndMenu(tag,
                    isExpanded = openTagBox == tag,
                    onOpen = { openTagBox = tag },
                    onDismiss = { openTagBox = null },
                    onTagRemoved = {t -> openTagBox = null
                        viewModel.removeTag(context,t)},
                    onTagEdit = {t -> openTagBox = null
                        editTag = t})
            }
            Card(shape = RoundedCornerShape(15.dp), modifier = Modifier.clickable(onClick = {openTagSheet = true})){
                Text("+ Add Tag",Modifier.padding(9.dp,4.dp), style = StyleUtils.tagText)
            }
        }

        //Image of Recipe
        Card( Modifier
            .fillMaxWidth()
            .aspectRatio(1.25f)
            .padding(0.dp, 10.dp),
            elevation = CardDefaults.cardElevation(5.dp),
            shape = RoundedCornerShape(10.dp)){
            AsyncImage(
                //model = "file:///android_asset/pictures/"+ recipe.name + ".jpg",
                model = recipe.images.firstOrNull()?.let {
                    File(context.filesDir, "images/$it")
                },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                placeholder = painterResource(R.drawable.placeholder)
            )
            //Image(recipe.img,recipe.name, contentScale = ContentScale.Crop)
        }

        Button({}) {
            Text("Double of Halve")
        }

        if(recipe.stages.isEmpty()){
            StageCard(RecipeStage(""),true,onStageEdited={editStage=it},onStageRemove={})
        }
        else {
            val onlyStage = recipe.stages.size == 1

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for((index, stage) in recipe.stages.withIndex()){
                    StageCard(
                        stage = stage,
                        onlyStage = onlyStage,
                        canMoveUp = index > 0,
                        canMoveDown = index < recipe.stages.size - 1,
                        onStageEdited = {editStage=it},
                        onStageRemove = {removedStage=it},
                        onMoveUp = { viewModel.moveStageUp(context, index) },
                        onMoveDown = { viewModel.moveStageDown(context, index) }
                    )
                }
                AddStageButtonCard({viewModel.addStage(context)})
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        //opening stage editing sheet
        if(editStage!=null){
            ModalBottomSheet(
                onDismissRequest = { editStage = null },
                sheetState = editingStageSheetState
            ){
                EditStageBottomSheet(stage=editStage!!, { stage-> viewModel.editStage(context,stage) },{editStage=null})
            }
        }

        //opening a tag-adding sheet
        if(openTagSheet){
            ModalBottomSheet(
                onDismissRequest = { openTagSheet = false },
                sheetState = tagSheetState
            ){
                BottomTagSheet(recipe,recipeRepository.getTagsWithout(recipe),
                    {tag->viewModel.addTag(context,tag.lowercase())},
                    {t -> viewModel.removeTag(context,t)},
                    {openTagSheet=false})
            }
        }

        //opening a tag-editing sheet
        if(editTag != null){
            ModalBottomSheet(
                onDismissRequest = { editTag = null },
                sheetState = editTagSheetState
            ){
                EditTagBottomSheet(
                    tag = editTag!!,
                    onTagEdited = { oldTag, newTag -> viewModel.editTag(context, oldTag, newTag.lowercase()) },
                    onDismiss = { editTag = null }
                )
            }
        }

        //opens alert regarding deleting a stage
        if(removedStage != null){
            if(removedStage!!.recipeInstruct.isEmpty() && removedStage!!.ingredients.isEmpty()){
                viewModel.removeStage(context, removedStage!!)
                removedStage = null
            }
            else{
                StageRemoveAlert(
                    onDismissRequest = { removedStage = null },
                    onConfirmation = {
                        viewModel.removeStage(context, removedStage!!)
                        removedStage = null
                    }
                )
            }
        }

        if(openNameSheet){
            ModalBottomSheet(
                onDismissRequest = { openNameSheet = false },
                sheetState = nameSheetState
            ){
                EditNameBottomSheet(recipe.name,{newName->viewModel.editName(context,newName)},{openNameSheet=false})
            }
        }

        if(openEditBooksSheet){
            ModalBottomSheet(
                onDismissRequest = { openEditBooksSheet = false },
                sheetState = editBooksSheetState
            ){
                EditCookbooksSheet(recipe,
                    recipeRepository.getCookbooksWithout(recipe),
                    { recipeBook->viewModel.addBook(context,recipeBook)},
                    {recipeBook->viewModel.removeBook(context,recipeBook)},
                    {openEditBooksSheet=false})
            }
        }

        if(openDeleteDialog){
            DeleteRecipeAlert(
                onDismissRequest = { openDeleteDialog = false },
                onConfirmation = {
                    openDeleteDialog = false
                    viewModel.deleteRecipe(context)
                    navController.popBackStack()
                }
            )
        }
    }
}


@Composable
fun EditNameBottomSheet(
    recipeName:String,
    onNameEdited: (String) -> Unit,
    onDismiss: () -> Unit
){
    val nameField = rememberTextFieldState(initialText = recipeName)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(5.dp))
    {
        Row {
            Text("Edit Recipe Name", modifier=Modifier.weight(1f),style = StyleUtils.bigTitle)
            Button(onClick = {
                onNameEdited(nameField.text.toString())
                onDismiss()})
            {
                Text("Save")
            }
            Button(onClick = {onDismiss()}) {
                Text("Cancel")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            state = nameField,
            placeholder = { Text("") },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun EditCookbooksSheet(
    recipe: AppRecipe,
    cookbooksWithout: List<String>,
    onBookAdded: (String) -> Unit,
    onBookRemoved: (String) -> Unit,
    onDismiss: () -> Unit,
){

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
        .fillMaxSize()
        .padding(10.dp)
        .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row{
            Text("Add or Remove from Cookbooks",modifier=Modifier.weight(1f), style = StyleUtils.bigTitle)
            Button(onClick = {onDismiss()}) {
                Text("Exit")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("Books the Recipe is in", modifier = Modifier, style = StyleUtils.regularText)
        Text("tap a book to remove the recipe from it", modifier = Modifier, style = StyleUtils.regularText)
        FlowRow(modifier= Modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            for (book in recipe.cookbooks){
                Card(shape = RoundedCornerShape(15.dp),modifier = Modifier.clickable(onClick = {
                    if(recipe.cookbooks.size<=1){
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                "A recipe must belong to at least one cookbook."
                            )
                        }
                    }
                    else{
                        onBookRemoved(book)
                    }
                })){
                    Text(book,Modifier.padding(9.dp,4.dp),style = StyleUtils.regularText)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("Other Books in App", modifier = Modifier, style = StyleUtils.regularText)
        Text("tap a book to add the recipe to it", modifier = Modifier, style = StyleUtils.regularText)
        FlowRow(modifier= Modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            for (book in cookbooksWithout){
                Card(shape = RoundedCornerShape(15.dp),
                    modifier = Modifier.clickable(onClick = { onBookAdded(book) }))
                {
                    Text(book,Modifier.padding(9.dp,4.dp),style = StyleUtils.regularText)
                }
            }
        }

        SnackbarHost(hostState = snackbarHostState)


    }
}

@Composable
fun TopBarDropDown(
    isExpanded: Boolean,
    onDismiss: () -> Unit,
    onEditCookbooks: () -> Unit,
    onAddImage: () -> Unit,
    onDeleteRecipe: () -> Unit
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
            text = { Text("Add or Remove to Cookbooks") },
            onClick = { onEditCookbooks() }
        )
        DropdownMenuItem(
            text = { Text("Add Image") },
            onClick = { onAddImage() }
        )
        DropdownMenuItem(
            text = { Text("Delete Recipe") },
            onClick = { onDeleteRecipe() }
        )
    }
}

//========================== Stages ==========================

//Wraps a stage as a card. If card is expanded - calls ExpandedStageContent, if not, presents only a line
@Composable
fun StageCard(
    stage: RecipeStage,
    onlyStage: Boolean,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onStageEdited: (updatedStage: RecipeStage) -> Unit,
    onStageRemove: (removedStage: RecipeStage) -> Unit,
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {}
){
    //controls if the cards are expanded by default or not
    var expanded by remember { mutableStateOf (false) }
    Card(Modifier
        .fillMaxWidth()
        .clickable(onClick = { expanded = !expanded }),
        elevation = CardDefaults.cardElevation(5.dp),
        shape = RoundedCornerShape(10.dp))
    {
        //if only stage - expanded by default
        if(onlyStage){
            ExpandedStageContent(
                stage = stage,
                onlyStage = true,
                canMoveUp = canMoveUp,
                canMoveDown = canMoveDown,
                onStageEdited = onStageEdited,
                onStageRemove = onStageRemove,
                onMoveUp = onMoveUp,
                onMoveDown = onMoveDown
            )
        }
        //if more than one stage, can be expanded
        else if(expanded){
            ExpandedStageContent(
                stage = stage,
                onlyStage = false,
                canMoveUp = canMoveUp,
                canMoveDown = canMoveDown,
                onStageEdited = onStageEdited,
                onStageRemove = onStageRemove,
                onMoveUp = onMoveUp,
                onMoveDown = onMoveDown
            )
        }
        //more than one stage, not expanded
        else{
            Row(Modifier
                .fillMaxWidth()
                .padding(vertical = 5.dp, horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stage.title, modifier=Modifier.weight(1f),style = StyleUtils.smallTitle)
                if (canMoveUp) {
                    IconButton(onClick = onMoveUp) {
                        Icon(painter = painterResource(R.drawable.outline_arrow_upward_24), contentDescription = "Move Up")
                    }
                }
                if (canMoveDown) {
                    IconButton(onClick = onMoveDown) {
                        Icon(painter = painterResource(R.drawable.outline_arrow_downward_24), contentDescription = "Move Down")
                    }
                }
                Icon(painter = painterResource(R.drawable.outline_arrow_drop_down_24), contentDescription = "expand")
            }

        }
    }
}

//A stage that shows its full info - ingredients and instructions. Is called from StageCard
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpandedStageContent(
    stage: RecipeStage,
    onlyStage: Boolean,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onStageEdited: (updatedStage: RecipeStage) -> Unit,
    onStageRemove: (removedStage: RecipeStage) -> Unit,
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {}
){
    Column(Modifier
        .fillMaxWidth()
        .padding(10.dp)) {
        if(!onlyStage){
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stage.title, modifier=Modifier.weight(1f),style = StyleUtils.smallTitle)
                if (canMoveUp) {
                    IconButton(onClick = onMoveUp) {
                        Icon(painter = painterResource(R.drawable.outline_arrow_upward_24), contentDescription = "Move Up")
                    }
                }
                if (canMoveDown) {
                    IconButton(onClick = onMoveDown) {
                        Icon(painter = painterResource(R.drawable.outline_arrow_downward_24), contentDescription = "Move Down")
                    }
                }
                IconButton(onClick = {onStageRemove(stage)}) {
                    Icon(painter = painterResource(R.drawable.outline_delete_24), contentDescription = "Remove Stage")
                }
                IconButton(onClick = { onStageEdited(stage)}) {
                    Icon(painter = painterResource(R.drawable.baseline_edit_24), contentDescription = "Edit Stage")
                }
                Icon(painter = painterResource(R.drawable.baseline_arrow_drop_up_24), contentDescription = "expand")
            }
            Text("Ingredients",style = StyleUtils.smallTitle)
        }
        else{
            //Ingredients
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ingredients",modifier=Modifier.weight(1f),style = StyleUtils.smallTitle)
                IconButton(onClick = { onStageEdited(stage) }) {
                    Icon(painter = painterResource(R.drawable.baseline_edit_24), contentDescription = "expand")
                }
            }
        }
        Text(stage.getIngredAsText(), style = StyleUtils.regularText)

        Spacer(Modifier.height(25.dp))

        //Instructions
        Text("Instructions", style = StyleUtils.smallTitle)
        Text(stage.getInstructAsText(), style = StyleUtils.regularText)
    }
}

@Composable
fun EditStageBottomSheet(
    stage:RecipeStage,
    onStageEdited: (RecipeStage) -> Unit,
    onDismiss: () -> Unit
){
    val titleField = rememberTextFieldState(initialText = stage.title)
    val ingredField = rememberTextFieldState(initialText = stage.getIngredAsText())
    val instructField = rememberTextFieldState(initialText = stage.getInstructAsText())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(5.dp))
    {
        Row {
            Text("Edit Stage", modifier=Modifier.weight(1f),style = StyleUtils.bigTitle)
            Button(onClick = {onStageEdited(stage.copy(
                title = titleField.text.toString(),
                ingredients = ingredField.text.toString().split("\n"),
                recipeInstruct = instructField.text.toString().split("\n")))
            onDismiss()})
            {
                Text("Save")
            }
            Button(onClick = {onDismiss()}) {
                Text("Cancel")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("Edit Title",style = StyleUtils.smallTitle)
        OutlinedTextField(
            state = titleField,
            placeholder = { Text("Insert Stage Title") },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text("Edit Ingredients",style = StyleUtils.smallTitle)
        OutlinedTextField(
            state = ingredField,
            placeholder = { Text("Insert Stage Ingredients") },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text("Edit Instructions",style = StyleUtils.smallTitle)
        OutlinedTextField(
            state = instructField,
            placeholder = { Text("Insert Stage Instructions") },
            modifier = Modifier.fillMaxWidth()
        )


    }

}

@Composable
fun AddStageButtonCard(onClick: () -> Unit){
    Card(Modifier
        .fillMaxWidth()
        .clickable(onClick = { onClick() }),
        elevation = CardDefaults.cardElevation(5.dp),
        shape = RoundedCornerShape(10.dp))
    {
        Row(Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp, horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Text("Add Stage", modifier=Modifier,style = StyleUtils.smallTitle)
            Icon(painter = painterResource(R.drawable.baseline_add_24), contentDescription = "expand")
        }
    }
}

@Composable
fun StageRemoveAlert(
    onDismissRequest: () -> Unit,
    onConfirmation: () -> Unit,
    ) {
    AlertDialog(
        icon = { Icon(painter = painterResource(R.drawable.outline_delete_24), contentDescription = "Remove Stage")},
        title = { Text(text = "Remove Stage") },
        text = { Text(text = "Are you sure you would like to remove this stage?") },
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

@Composable
fun DeleteRecipeAlert(
    onDismissRequest: () -> Unit,
    onConfirmation: () -> Unit,
) {
    AlertDialog(
        icon = { Icon(painter = painterResource(R.drawable.outline_delete_24), contentDescription = "Delete Recipe")},
        title = { Text(text = "Delete Recipe") },
        text = { Text(text = "Are you sure you would like to delete this recipe?") },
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

//======================= Tags Editing =======================

@Composable
fun EditTagBottomSheet(
    tag: String,
    onTagEdited: (oldTag: String, newTag: String) -> Unit,
    onDismiss: () -> Unit
){
    val tagField = rememberTextFieldState(initialText = tag)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(5.dp))
    {
        Row {
            Text("Edit Tag", modifier=Modifier.weight(1f),style = StyleUtils.bigTitle)
            Button(onClick = {
                val newTag = tagField.text.toString().trim()
                if (newTag.isNotEmpty()) {
                    onTagEdited(tag, newTag)
                }
                onDismiss()
            })
            {
                Text("Save")
            }
            Button(onClick = {onDismiss()}) {
                Text("Cancel")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("Editing the Tag will edit it across all other recipes",modifier = Modifier, style = StyleUtils.regularText)
        OutlinedTextField(
            state = tagField,
            placeholder = { Text("Insert Tag Name") },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun TagAndMenu(tag: String,
               isExpanded: Boolean,
               onTagRemoved: (String) -> Unit,
               onTagEdit: (String) -> Unit,
               onOpen: () -> Unit,
               onDismiss: () -> Unit,)
{
    Card(
        shape = RoundedCornerShape(15.dp),
        modifier = Modifier.clickable(onClick = { onOpen() })
    ) {
        Text(tag, Modifier.padding(9.dp, 4.dp), style = StyleUtils.tagText)
        DropdownMenu(
            expanded = isExpanded,
            onDismissRequest = { onDismiss() },
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 8.dp,
            shadowElevation = 8.dp
        )
        {
            DropdownMenuItem(
                text = { Text("Remove Tag") },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.outline_delete_24),
                        contentDescription = "expand"
                    )
                },
                onClick = { onTagRemoved(tag) }
            )
            DropdownMenuItem(
                text = { Text("Edit Tag")},
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.baseline_edit_24),
                        contentDescription = "edit"
                    )
                },
                onClick = { onTagEdit(tag) }
            )
        }
    }
}

@Composable
fun BottomTagSheet(
    recipe: AppRecipe,
    tags:List<String>,
    onTagAdded: (String) -> Unit,
    onTagRemoved: (String) -> Unit,
    onDismiss: () -> Unit
){
    val textFieldState = rememberTextFieldState()
    val query = textFieldState.text.toString()

    val filteredTags = tags.filter {
        it.contains(query, ignoreCase = true)
    }

    val showCreateTag = query.isNotEmpty() &&
            tags.none { it.equals(query, true) } &&
            recipe.tags.none { it.equals(query, true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(5.dp))
    {
        Row{
            Text("Add & Remove Tags", modifier=Modifier.weight(1f),style = StyleUtils.bigTitle)
            Button(onClick = { onDismiss() }) {
                Text("Save")
            }
            /*
            Button(onClick = {onDismiss()}) {
                Text("Cancel")
            }
             */
        }

        OutlinedTextField(
            state = textFieldState,
            lineLimits = TextFieldLineLimits.SingleLine,
            placeholder = { Text("Add or search tag") },
            modifier = Modifier.fillMaxWidth()
        )


        Spacer(modifier = Modifier.height(10.dp))
        Text("Recipe Tags",modifier = Modifier)
        FlowRow(modifier= Modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            for (tag in recipe.tags){
                Card(shape = RoundedCornerShape(15.dp),
                    modifier = Modifier.clickable(onClick = { onTagRemoved(tag) }))
                {
                    Text(tag,Modifier.padding(9.dp,4.dp),fontSize = 18.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(15.dp))
        Text("Add tags",modifier = Modifier)
        FlowRow(modifier= Modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            for (tag in filteredTags){
                Card(shape = RoundedCornerShape(15.dp),
                    modifier = Modifier.clickable(onClick = { onTagAdded(tag) }))
                {
                    Text(tag,Modifier.padding(9.dp,4.dp),fontSize = 18.sp)
                }
            }

            if(showCreateTag){
                Card(shape = RoundedCornerShape(15.dp),
                    modifier = Modifier.clickable(onClick = {onTagAdded(query) }))
                {
                    Text("Add \"$query\"",Modifier.padding(9.dp,4.dp),fontSize = 18.sp)
                }
            }
        }
    }
}

//=============================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipePage(recipeRepository : RecipeRepository,
               recipeId: String,
               modifier: Modifier = Modifier,
               navController: NavController,
               from: String,
               setTopBarActions: (@Composable RowScope.() -> Unit) -> Unit,
){
    var recipe = recipeRepository.getRecipe(recipeId)
    RecipePageLayout(recipeRepository,recipe,modifier,navController,from,setTopBarActions)
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(showBackground = true, showSystemUi = true)
//@Preview(device = Devices.PIXEL_TABLET, showSystemUi = true)
@Composable
fun RecipeDetailsPreview() {
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())
    //TagAndMenu("Sweets",true,{tag->},{},{})

    /*
    EditCookbooksSheet(SearchUtils.exampleRec(),
        arrayListOf("One","Two"),{ },
        {},{})
    */

    /*
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = { }, sheetState = sheetState){
        EditNameBottomSheet(SearchUtils.exampleRec().name,{},{})
    }

     */

    /*
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = { }, sheetState = sheetState){
        EditStageBottomSheet(SearchUtils.exampleRec().stages[0],{},{})
    }
     */


    RecipeAppTheme {Scaffold(modifier = Modifier
        .fillMaxSize()
        .nestedScroll(scrollBehavior.nestedScrollConnection),topBar = { TopAppBar(colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface,titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    ),title = {Text("Hey")},navigationIcon = {Row(modifier = Modifier, verticalAlignment = Alignment.CenterVertically) {IconButton(onClick = { /* do something */ }) {Icon(painter = painterResource(R.drawable.baseline_arrow_back_ios_24), contentDescription = "back") }
        Text("Home",style= StyleUtils.backButtonTitle)} }, actions = {
        IconButton(onClick = { /* do something */ }) {
            Icon(painter = painterResource(R.drawable.outline_more_vert_24), contentDescription = "More")
            DropdownMenu(
                expanded = true,
                onDismissRequest = { },
                shape = RoundedCornerShape(16.dp),
                tonalElevation = 8.dp,
                shadowElevation = 8.dp
            ){
                DropdownMenuItem(
                    text = { Text("Remove Tag") },
                    onClick = {}
                )
            }
        }
    }, scrollBehavior = scrollBehavior) }) { innerPadding ->
            val tags = mutableListOf<String>()
            tags.add("dessert")
            tags.add("asian")
            tags.add("sweet")
            tags.add("chocolate")
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            //ModalBottomSheet(onDismissRequest = { }, sheetState = sheetState)
            //{
                //BottomTagSheet(SearchUtils.exampleRec(),tags,{tag -> tags.add(tag)},{})
            //}

            RecipePageLayout(RecipeRepository(),
                RecipeRepository.exampleRec(),
                Modifier.padding(innerPadding),
                navController = rememberNavController(),
                "Back",
                {})

        }
    }

}




