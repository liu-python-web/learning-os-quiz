package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.state.DEFAULT_BANK_GROUP_NAME
import com.yiqiu.shirohaquiz.state.QuizBank
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.ui.components.ShirohaDangerConfirmDialog
import com.yiqiu.shirohaquiz.ui.components.disclosureMotion
import com.yiqiu.shirohaquiz.ui.components.pressFeedback
import com.yiqiu.shirohaquiz.ui.util.bankDisplayPath

@Composable
fun BankListScreen(
    onImport: () -> Unit,
    onOpenQuestionSearch: () -> Unit,
    onOpenBankDetail: (String) -> Unit
) {
    val context = LocalContext.current
    val activeBank = QuizRepository.activeBank()
    val practiceScopeType = QuizRepository.practiceScopeType
    val practiceScopeValue = QuizRepository.practiceScopeValue
    var editTarget by remember { mutableStateOf<QuizBank?>(null) }
    var editNameText by remember { mutableStateOf("") }
    var moveTarget by remember { mutableStateOf<QuizBank?>(null) }
    var moveGroupText by remember { mutableStateOf(DEFAULT_BANK_GROUP_NAME) }
    var deleteTarget by remember { mutableStateOf<QuizBank?>(null) }
    var collapsedGroups by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }

    if (editTarget != null) {
        AlertDialog(
            onDismissRequest = { editTarget = null },
            title = { Text("编辑题库信息") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editNameText,
                        onValueChange = { editNameText = it },
                        label = { Text("二级题库名") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val bank = editTarget
                        if (bank != null && editNameText.isNotBlank()) {
                            QuizRepository.renameBank(
                                context = context,
                                bankId = bank.id,
                                newName = editNameText
                            )
                        }
                        editTarget = null
                    }
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { editTarget = null }) { Text("取消") }
            }
        )
    }

    if (moveTarget != null) {
        AlertDialog(
            onDismissRequest = { moveTarget = null },
            title = { Text("移动到分组") },
            text = {
                OutlinedTextField(
                    value = moveGroupText,
                    onValueChange = { moveGroupText = it },
                    label = { Text("目标一级分组") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val bank = moveTarget
                        if (bank != null && moveGroupText.isNotBlank()) {
                            QuizRepository.updateBankInfo(
                                context = context,
                                bankId = bank.id,
                                newGroupName = moveGroupText,
                                newName = bank.name
                            )
                        }
                        moveTarget = null
                    }
                ) { Text("移动") }
            },
            dismissButton = {
                TextButton(onClick = { moveTarget = null }) { Text("取消") }
            }
        )
    }

    deleteTarget?.let { bank ->
        ShirohaDangerConfirmDialog(
            title = "确认删除题库？",
            message = "将删除“${bankDisplayPath(bank)}”，并清理这份题库关联的错题、斩题和学习记录。操作不可撤销。",
            confirmText = "确认删除",
            onDismiss = { deleteTarget = null },
            onConfirm = {
                QuizRepository.deleteBank(context, bank.id)
                deleteTarget = null
            }
        )
    }

    val groupedBanks = QuizRepository.banks
        .groupBy { it.groupName.ifBlank { DEFAULT_BANK_GROUP_NAME } }
        .entries
        .sortedBy { entry -> if (entry.key == DEFAULT_BANK_GROUP_NAME) "" else entry.key }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 18.dp + LocalDockInset.current),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text("题库管理", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onImport, shape = LearningBankOptionShape, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("导入题库") }
                OutlinedButton(onClick = onOpenQuestionSearch, shape = LearningBankOptionShape, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text("搜索题目")
                }
            }
        }
        if (groupedBanks.isEmpty()) {
            item { Text("还没有题库。导入后会按分组在这里显示。", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            item { Text("练习范围 · ${QuizRepository.currentPracticeScopeLabel()}",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        groupedBanks.forEach { (name, banksInGroup) ->
            val expanded = name !in collapsedGroups
            val currentScope = practiceScopeType == QuizRepository.PRACTICE_SCOPE_GROUP && practiceScopeValue == name
            item(key = "group:$name") {
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).heightIn(min = 48.dp)
                        .clip(LearningBankOptionShape).background(wallpaperRowColor()).clickable {
                        collapsedGroups = if (expanded) collapsedGroups + name else collapsedGroups - name
                    }.padding(horizontal = 8.dp).semantics { stateDescription = if (expanded) "已展开" else "已收起" },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = disclosureMotion(expanded))
                        Text(name, Modifier.padding(start = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    }
                    TextButton(enabled = !currentScope, modifier = Modifier.heightIn(min = 48.dp), onClick = {
                        QuizRepository.setPracticeGroupScope(context, name)
                    }) { Text(if (currentScope) "当前范围" else "设为练习范围") }
                }
            }
            if (expanded) {
                items(banksInGroup, key = { "bank:${it.id}" }) { bank ->
                    BankRow(
                        bank = bank,
                        isActive = bank.id == activeBank?.id,
                        isPracticeScope = practiceScopeType == QuizRepository.PRACTICE_SCOPE_BANK && practiceScopeValue == bank.id,
                        onOpen = { onOpenBankDetail(bank.id) },
                        onSetActive = {
                            if (QuizRepository.examQuestions.isNotEmpty() && !QuizRepository.examFinished) {
                                QuizRepository.setPracticeBankScope(context, bank.id)
                            } else {
                                QuizRepository.setActiveBank(context, bank.id)
                            }
                        },
                        onEdit = { editTarget = bank; editNameText = bank.name },
                        onMove = { moveTarget = bank; moveGroupText = bank.groupName.ifBlank { DEFAULT_BANK_GROUP_NAME } },
                        onDelete = { deleteTarget = bank }
                    )
                }
            }
        }
    }
}

@Composable
private fun BankRow(
    bank: QuizBank,
    isActive: Boolean,
    isPracticeScope: Boolean,
    onOpen: () -> Unit,
    onSetActive: () -> Unit,
    onEdit: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val interactions = remember { MutableInteractionSource() }
    ListItem(
        leadingContent = { Icon(androidx.compose.material.icons.Icons.Rounded.AutoStories, null,
            tint = MaterialTheme.colorScheme.primary) },
        headlineContent = { Text(bank.name) },
        supportingContent = {
            val status = when {
                isPracticeScope -> " · 当前练习范围"
                isActive -> " · 当前题库"
                else -> ""
            }
            Text("${bank.questions.size} 题$status")
        },
        trailingContent = {
            Box {
                IconButton(onClick = { expanded = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "${bank.name}的操作")
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    DropdownMenuItem(text = { Text("设为练习范围") }, enabled = !isPracticeScope,
                        onClick = { expanded = false; onSetActive() })
                    DropdownMenuItem(text = { Text("编辑题库信息") }, onClick = { expanded = false; onEdit() })
                    DropdownMenuItem(text = { Text("移动到分组") }, onClick = { expanded = false; onMove() })
                    if (bank.id != "demo-bank") {
                        DropdownMenuItem(text = { Text("删除题库") }, onClick = { expanded = false; onDelete() })
                    }
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = wallpaperRowColor()),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clip(LearningBankOptionShape).clickable(interactionSource = interactions,
                indication = androidx.compose.foundation.LocalIndication.current, onClick = onOpen)
            .then(pressFeedback(interactions))
    )
}
