package com.hubmoney.app.presentation.categories

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SubdirectoryArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hubmoney.app.core.theme.HubMoneyTheme
import com.hubmoney.app.core.theme.HubMoneyTokens
import com.hubmoney.app.core.ui.CategoryBadgeIcon
import com.hubmoney.app.core.ui.ColorPickerRow
import com.hubmoney.app.core.ui.ConfirmDialog
import com.hubmoney.app.core.ui.EmptyStateView
import com.hubmoney.app.core.ui.IconCatalog
import com.hubmoney.app.core.ui.IconPickerGrid
import com.hubmoney.app.core.ui.LoadingScreen
import com.hubmoney.app.core.ui.PillSegmentedSelector
import com.hubmoney.app.core.ui.StatusPill
import com.hubmoney.app.core.ui.SurfaceSectionCard
import com.hubmoney.app.core.ui.hubMoneyTopBarColors
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.CategoryType
import com.hubmoney.app.domain.model.CategoryWithSubcategories
import com.hubmoney.app.domain.model.Subcategory
import kotlinx.coroutines.flow.SharedFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    uiState: CategoriesUiState,
    messages: SharedFlow<String>,
    onSelectType: (CategoryType) -> Unit,
    onToggleExpand: (String) -> Unit,
    onSaveCategory: (
        existing: Category?,
        name: String,
        type: CategoryType,
        iconKey: String,
        colorHex: String,
        isActive: Boolean,
        onSaved: () -> Unit
    ) -> Unit,
    onToggleCategoryActive: (Category) -> Unit,
    onDeleteCategory: (Category) -> Unit,
    onSaveSubcategory: (
        categoryId: String,
        existing: Subcategory?,
        name: String,
        isActive: Boolean,
        onSaved: () -> Unit
    ) -> Unit,
    onToggleSubcategoryActive: (Subcategory) -> Unit,
    onDeleteSubcategory: (Subcategory) -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var deletingCategory by remember { mutableStateOf<Category?>(null) }

    var subDialogParent by remember { mutableStateOf<Category?>(null) }
    var editingSubcategory by remember { mutableStateOf<Subcategory?>(null) }
    var deletingSubcategory by remember { mutableStateOf<Subcategory?>(null) }

    LaunchedEffect(messages) {
        messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = hubMoneyTopBarColors(),
                title = {
                    Text(
                        text = "Kategori & Subkategori",
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
            )
        },
        floatingActionButton = {
            if (!uiState.isLoading) {
                FloatingActionButton(
                    onClick = {
                        editingCategory = null
                        showCategoryDialog = true
                    },
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 2.dp,
                        pressedElevation = 4.dp
                    )
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Tambah kategori")
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (uiState.isLoading) {
            LoadingScreen()
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            PillSegmentedSelector(
                options = CategoryType.entries,
                selected = uiState.selectedType,
                labelProvider = { it.label },
                onSelect = onSelectType,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            Spacer(Modifier.height(8.dp))

            // Subtle 1-line helper strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Nonaktifkan item untuk menyembunyikannya dari form baru.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (uiState.groupedItems.isEmpty()) {
                    item {
                        SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                            EmptyStateView(
                                title = "Belum ada kategori ${uiState.selectedType.label.lowercase()}",
                                subtitle = "Tambahkan kategori untuk mengelompokkan transaksi.",
                                icon = Icons.Rounded.Category,
                                compact = true,
                                actionLabel = "Tambah Kategori",
                                onAction = {
                                    editingCategory = null
                                    showCategoryDialog = true
                                }
                            )
                        }
                    }
                } else {
                    items(uiState.groupedItems, key = { it.category.id }) { item ->
                        CategoryExpandableCard(
                            item = item,
                            expanded = item.category.id in uiState.expandedCategoryIds,
                            onToggleExpand = { onToggleExpand(item.category.id) },
                            onEditCategory = {
                                editingCategory = item.category
                                showCategoryDialog = true
                            },
                            onToggleCategoryActive = { onToggleCategoryActive(item.category) },
                            onDeleteCategory = { deletingCategory = item.category },
                            onAddSubcategory = {
                                subDialogParent = item.category
                                editingSubcategory = null
                            },
                            onEditSubcategory = { sub ->
                                subDialogParent = item.category
                                editingSubcategory = sub
                            },
                            onToggleSubcategoryActive = onToggleSubcategoryActive,
                            onDeleteSubcategory = { sub -> deletingSubcategory = sub }
                        )
                    }
                }
            }
        }
    }

    if (showCategoryDialog) {
        CategoryFormDialog(
            existing = editingCategory,
            defaultType = uiState.selectedType,
            isSaving = uiState.isSaving,
            onDismiss = { showCategoryDialog = false },
            onSave = { name, type, iconKey, colorHex, isActive ->
                onSaveCategory(editingCategory, name, type, iconKey, colorHex, isActive) {
                    showCategoryDialog = false
                }
            }
        )
    }

    subDialogParent?.let { parent ->
        SubcategoryFormDialog(
            parentName = parent.name,
            existing = editingSubcategory,
            isSaving = uiState.isSaving,
            onDismiss = { subDialogParent = null },
            onSave = { name, isActive ->
                onSaveSubcategory(parent.id, editingSubcategory, name, isActive) {
                    subDialogParent = null
                }
            }
        )
    }

    deletingCategory?.let { cat ->
        ConfirmDialog(
            title = "Hapus Kategori?",
            message = "Kategori '${cat.name}' akan dihapus. Jika sudah memiliki transaksi atau subkategori, nonaktifkan saja.",
            confirmLabel = "Hapus",
            isDestructive = true,
            onConfirm = {
                deletingCategory = null
                onDeleteCategory(cat)
            },
            onDismiss = { deletingCategory = null }
        )
    }

    deletingSubcategory?.let { sub ->
        ConfirmDialog(
            title = "Hapus Subkategori?",
            message = "Subkategori '${sub.name}' akan dihapus. Jika sudah dipakai transaksi, nonaktifkan saja.",
            confirmLabel = "Hapus",
            isDestructive = true,
            onConfirm = {
                deletingSubcategory = null
                onDeleteSubcategory(sub)
            },
            onDismiss = { deletingSubcategory = null }
        )
    }
}

@Composable
private fun CategoryExpandableCard(
    item: CategoryWithSubcategories,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onEditCategory: () -> Unit,
    onToggleCategoryActive: () -> Unit,
    onDeleteCategory: () -> Unit,
    onAddSubcategory: () -> Unit,
    onEditSubcategory: (Subcategory) -> Unit,
    onToggleSubcategoryActive: (Subcategory) -> Unit,
    onDeleteSubcategory: (Subcategory) -> Unit
) {
    val category = item.category
    val alpha = if (category.isActive) 1f else 0.55f

    SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(start = 14.dp, end = 6.dp, top = 11.dp, bottom = 11.dp)
        ) {
            CategoryBadgeIcon(
                iconKey = category.iconKey,
                colorHex = category.colorHex,
                sizeDp = 40,
                alpha = alpha
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = category.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!category.isActive) {
                        StatusPill(
                            text = "Nonaktif",
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (item.subcategories.isEmpty()) "0 subkategori" else "${item.subcategories.size} sub",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = category.isActive,
                onCheckedChange = { onToggleCategoryActive() }
            )
            IconButton(onClick = onToggleExpand) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = "Lihat subkategori",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(
                    thickness = HubMoneyTokens.HairlineWidth,
                    color = HubMoneyTheme.semantic.borderSubtle
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onAddSubcategory) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Subkategori", style = MaterialTheme.typography.labelLarge)
                    }
                    Row {
                        IconButton(onClick = onEditCategory) {
                            Icon(
                                Icons.Rounded.Edit,
                                contentDescription = "Edit kategori",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = onDeleteCategory) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Hapus kategori",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                if (item.subcategories.isEmpty()) {
                    Text(
                        text = "Belum ada subkategori.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                } else {
                    item.subcategories.forEachIndexed { idx, sub ->
                        val subAlpha = if (category.isActive && sub.isActive) 1f else 0.52f
                        HorizontalDivider(
                            thickness = HubMoneyTokens.HairlineWidth,
                            color = HubMoneyTheme.semantic.borderSubtle,
                            modifier = Modifier.padding(start = 42.dp, end = 16.dp)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onEditSubcategory(sub) }
                                .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.SubdirectoryArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = subAlpha),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sub.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = subAlpha)
                                )
                                if (!sub.isActive) {
                                    Text(
                                        text = "Subkategori nonaktif",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else if (!category.isActive) {
                                    Text(
                                        text = "Ikut nonaktif (induk nonaktif)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = sub.isActive,
                                onCheckedChange = { onToggleSubcategoryActive(sub) }
                            )
                            IconButton(onClick = { onDeleteSubcategory(sub) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Hapus subkategori",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        if (idx == item.subcategories.lastIndex) {
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryFormDialog(
    existing: Category?,
    defaultType: CategoryType,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, type: CategoryType, iconKey: String, colorHex: String, isActive: Boolean) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var type by remember { mutableStateOf(existing?.type ?: defaultType) }
    var iconKey by remember { mutableStateOf(existing?.iconKey ?: "category") }
    var colorHex by remember {
        mutableStateOf(
            existing?.colorHex ?: if (defaultType == CategoryType.INCOME) "#059669" else "#E65100"
        )
    }
    var isActive by remember { mutableStateOf(existing?.isActive ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Tambah Kategori" else "Edit Kategori") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Kategori") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Tipe Kategori", style = MaterialTheme.typography.labelLarge)
                if (existing == null) {
                    PillSegmentedSelector(
                        options = CategoryType.entries,
                        selected = type,
                        labelProvider = { it.label },
                        onSelect = { type = it }
                    )
                } else {
                    StatusPill(
                        text = type.label,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                Text("Ikon", style = MaterialTheme.typography.labelLarge)
                IconPickerGrid(
                    options = IconCatalog.categoryIcons,
                    selectedKey = iconKey,
                    accentHex = colorHex,
                    onSelect = { iconKey = it }
                )

                Text("Warna", style = MaterialTheme.typography.labelLarge)
                ColorPickerRow(selectedHex = colorHex, onSelect = { colorHex = it })

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Kategori Aktif", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                shape = RoundedCornerShape(12.dp),
                onClick = { onSave(name, type, iconKey, colorHex, isActive) }
            ) {
                Text(if (isSaving) "Menyimpan..." else "Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Batal") }
        }
    )
}

@Composable
private fun SubcategoryFormDialog(
    parentName: String,
    existing: Subcategory?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, isActive: Boolean) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var isActive by remember { mutableStateOf(existing?.isActive ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Tambah Subkategori" else "Edit Subkategori") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Kategori induk: $parentName",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Subkategori") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Subkategori Aktif", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                shape = RoundedCornerShape(12.dp),
                onClick = { onSave(name, isActive) }
            ) {
                Text(if (isSaving) "Menyimpan..." else "Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Batal") }
        }
    )
}
