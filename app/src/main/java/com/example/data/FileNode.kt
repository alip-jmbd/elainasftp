package com.example.data

data class FileNode(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val isExpanded: Boolean = false,
    val level: Int = 0,
    val size: Long = 0,
    val permissions: String = "",
    val children: List<FileNode> = emptyList(),
    val isLoaded: Boolean = false
)
