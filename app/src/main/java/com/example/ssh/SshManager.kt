package com.example.ssh

import android.util.Log
import com.example.data.FileNode
import com.example.data.SftpProfile
import com.jcraft.jsch.ChannelShell
import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.util.Properties
import java.util.Vector

sealed class ConnectionState {
    object Disconnected : ConnectionState()
    object Connecting : ConnectionState()
    object Connected : ConnectionState()
    data class Error(val message: String) : ConnectionState()
}

object SshManager {
    private const val TAG = "SshManager"

    private var jsch = JSch()
    private var session: Session? = null
    private var shellChannel: ChannelShell? = null
    private var shellInput: InputStream? = null
    private var shellOutput: OutputStream? = null

    private val scope = CoroutineScope(Dispatchers.Default)
    private var terminalJob: Job? = null

    // Connection state flow
    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState

    // Terminal lines flow
    private val _terminalLines = MutableStateFlow<List<String>>(listOf("elaina.sftp Terminal ready."))
    val terminalLines: StateFlow<List<String>> = _terminalLines

    // SFTP Directory Root node flow
    private val _rootFileNode = MutableStateFlow<FileNode?>(null)
    val rootFileNode: StateFlow<FileNode?> = _rootFileNode

    // Active SFTP Profile
    var activeProfile: SftpProfile? = null
        private set

    // Shared flow to trigger disconnect popup notifications in UI
    private val _disconnectEvent = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val disconnectEvent: SharedFlow<String> = _disconnectEvent

    private val lock = Any()

    /**
     * Clear the terminal buffer
     */
    fun clearTerminal() {
        _terminalLines.value = listOf("elaina.sftp Terminal cleared.")
    }

    /**
     * Connect to the SFTP server and start terminal + load root file structure
     */
    fun connect(profile: SftpProfile, onComplete: (Boolean) -> Unit = {}) {
        scope.launch {
            try {
                _connectionState.value = ConnectionState.Connecting
                _terminalLines.value = listOf("Connecting to ${profile.host}:${profile.port}...")

                withContext(Dispatchers.IO) {
                    disconnectInternal()

                    jsch = JSch()
                    if (profile.authType == "PRIVATE_KEY" && !profile.privateKey.isNullOrEmpty()) {
                        jsch.addIdentity("key", profile.privateKey.toByteArray(Charsets.UTF_8), null, null)
                    }

                    val s = jsch.getSession(profile.username, profile.host, profile.port)
                    if (profile.authType == "PASSWORD" && !profile.password.isNullOrEmpty()) {
                        s.setPassword(profile.password)
                    }

                    val config = Properties()
                    config["StrictHostKeyChecking"] = "no"
                    s.setConfig(config)
                    s.connect(15000) // 15s timeout
                    session = s

                    // 1. Setup Shell for Interactive Terminal
                    val shell = s.openChannel("shell") as ChannelShell
                    shell.setPty(true)
                    shell.setPtyType("xterm-256color", 80, 24, 640, 480)
                    
                    shellInput = shell.inputStream
                    shellOutput = shell.outputStream
                    shell.connect(5000)
                    shellChannel = shell

                    // 2. Setup initial SFTP folder node
                    val sftp = s.openChannel("sftp") as ChannelSftp
                    sftp.connect(5000)
                    val homePath = sftp.pwd()
                    
                    val rootNode = FileNode(
                        name = homePath.substringAfterLast("/", homePath),
                        path = homePath,
                        isDirectory = true,
                        isExpanded = true,
                        level = 0,
                        isLoaded = true
                    )
                    
                    // Load root items
                    val children = loadSftpChildren(sftp, homePath, 1)
                    sftp.disconnect()

                    activeProfile = profile
                    _rootFileNode.value = rootNode.copy(children = children)
                    _connectionState.value = ConnectionState.Connected
                    _terminalLines.value = listOf("Connected successfully.", "Welcome to ${profile.host}!", "")

                    // Start Terminal stream reader
                    startTerminalReader()
                    onComplete(true)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Connection failed", e)
                val errMsg = e.localizedMessage ?: e.message ?: "Unknown error"
                _connectionState.value = ConnectionState.Error(errMsg)
                _terminalLines.value = listOf("Connection error: $errMsg")
                onComplete(false)
            }
        }
    }

    /**
     * Send input bytes/text to the terminal interactive shell
     */
    fun sendTerminalInput(text: String) {
        scope.launch(Dispatchers.IO) {
            try {
                shellOutput?.let { out ->
                    out.write(text.toByteArray(Charsets.UTF_8))
                    out.flush()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to write terminal input", e)
            }
        }
    }

    /**
     * Run SFTP operations within a safely managed background connection block
     */
    private suspend fun <T> withSftp(block: (ChannelSftp) -> T): T = withContext(Dispatchers.IO) {
        val s = session ?: throw Exception("SSH Session not active")
        if (!s.isConnected) throw Exception("SSH Session disconnected")
        val channel = s.openChannel("sftp") as ChannelSftp
        channel.connect(5000)
        try {
            block(channel)
        } finally {
            channel.disconnect()
        }
    }

    /**
     * Expand or Collapse a directory node in the tree structure
     */
    fun toggleDirectory(node: FileNode) {
        scope.launch {
            val root = _rootFileNode.value ?: return@launch
            if (node.isExpanded) {
                // Collapse
                val updatedRoot = collapseNodeInTree(root, node.path)
                _rootFileNode.value = updatedRoot
            } else {
                // Expand (load children if needed)
                try {
                    var finalChildren = node.children
                    if (!node.isLoaded) {
                        finalChildren = withSftp { sftp ->
                            loadSftpChildren(sftp, node.path, node.level + 1)
                        }
                    }
                    val updatedRoot = expandNodeInTree(root, node.path, finalChildren)
                    _rootFileNode.value = updatedRoot
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to expand directory", e)
                    _disconnectEvent.emit("Gagal membuka folder: ${e.localizedMessage}")
                }
            }
        }
    }

    /**
     * Read remote file content from the server
     */
    suspend fun readFileContent(filePath: String): String = withContext(Dispatchers.IO) {
        withSftp { sftp ->
            sftp.get(filePath).use { stream ->
                stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
        }
    }

    /**
     * Write file content back to the remote server
     */
    suspend fun saveFileContent(filePath: String, content: String) = withContext(Dispatchers.IO) {
        withSftp { sftp ->
            val tempStream = content.byteInputStream(Charsets.UTF_8)
            sftp.put(tempStream, filePath)
        }
    }

    /**
     * Create folder/file inside sftp
     */
    fun createRemoteItem(parentPath: String, name: String, isFolder: Boolean, onSuccess: () -> Unit) {
        scope.launch {
            try {
                val fullPath = if (parentPath.endsWith("/")) "$parentPath$name" else "$parentPath/$name"
                withSftp { sftp ->
                    if (isFolder) {
                        sftp.mkdir(fullPath)
                    } else {
                        sftp.put("".byteInputStream(), fullPath)
                    }
                }
                // Refresh directory tree
                refreshTree()
                onSuccess()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to create item", e)
                _disconnectEvent.emit("Gagal membuat item: ${e.localizedMessage}")
            }
        }
    }

    /**
     * Delete remote item (file or folder)
     */
    fun deleteRemoteItem(path: String, isFolder: Boolean, onSuccess: () -> Unit) {
        scope.launch {
            try {
                withSftp { sftp ->
                    if (isFolder) {
                        sftp.rmdir(path)
                    } else {
                        sftp.rm(path)
                    }
                }
                refreshTree()
                onSuccess()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to delete item", e)
                _disconnectEvent.emit("Gagal menghapus item: ${e.localizedMessage}")
            }
        }
    }

    /**
     * Force refresh the active folder structure tree
     */
    private suspend fun refreshTree() {
        val root = _rootFileNode.value ?: return
        try {
            val refreshedRoot = withSftp { sftp ->
                refreshNodeRecursively(sftp, root)
            }
            _rootFileNode.value = refreshedRoot
        } catch (e: Exception) {
            Log.e(TAG, "Failed to refresh tree", e)
        }
    }

    private fun refreshNodeRecursively(sftp: ChannelSftp, node: FileNode): FileNode {
        if (!node.isDirectory || !node.isExpanded) {
            return node
        }
        val loadedChildren = loadSftpChildren(sftp, node.path, node.level + 1)
        val updatedChildren = loadedChildren.map { child ->
            val existing = node.children.find { it.path == child.path }
            if (existing != null && existing.isExpanded) {
                refreshNodeRecursively(sftp, existing)
            } else {
                child
            }
        }
        return node.copy(children = updatedChildren, isLoaded = true)
    }

    /**
     * Helper to load children from remote path
     */
    private fun loadSftpChildren(sftp: ChannelSftp, folderPath: String, level: Int): List<FileNode> {
        val list = mutableListOf<FileNode>()
        try {
            @Suppress("UNCHECKED_CAST")
            val vector = sftp.ls(folderPath) as Vector<ChannelSftp.LsEntry>
            for (entry in vector) {
                val filename = entry.filename
                if (filename == "." || filename == "..") continue
                
                val fullPath = if (folderPath.endsWith("/")) "$folderPath$filename" else "$folderPath/$filename"
                val attrs = entry.attrs
                val isDir = attrs.isDir
                
                list.add(
                    FileNode(
                        name = filename,
                        path = fullPath,
                        isDirectory = isDir,
                        level = level,
                        size = attrs.size,
                        permissions = attrs.permissionsString
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "ls failed for $folderPath", e)
        }
        // Sort: directories first, then files
        return list.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
    }

    /**
     * Helper tree manipulation: Expand node
     */
    private fun expandNodeInTree(node: FileNode, pathToExpand: String, loadedChildren: List<FileNode>): FileNode {
        if (node.path == pathToExpand) {
            return node.copy(isExpanded = true, children = loadedChildren, isLoaded = true)
        }
        if (node.children.isEmpty()) return node
        
        val updatedChildren = node.children.map { child ->
            if (pathToExpand.startsWith(child.path) || pathToExpand == child.path) {
                expandNodeInTree(child, pathToExpand, loadedChildren)
            } else {
                child
            }
        }
        return node.copy(children = updatedChildren)
    }

    /**
     * Helper tree manipulation: Collapse node
     */
    private fun collapseNodeInTree(node: FileNode, pathToCollapse: String): FileNode {
        if (node.path == pathToCollapse) {
            return node.copy(isExpanded = false)
        }
        if (node.children.isEmpty()) return node
        
        val updatedChildren = node.children.map { child ->
            if (pathToCollapse.startsWith(child.path) || pathToCollapse == child.path) {
                collapseNodeInTree(child, pathToCollapse)
            } else {
                child
            }
        }
        return node.copy(children = updatedChildren)
    }

    /**
     * Background job to read SSH terminal character streams
     */
    private fun startTerminalReader() {
        terminalJob?.cancel()
        terminalJob = scope.launch(Dispatchers.IO) {
            val buffer = ByteArray(4096)
            try {
                val stream = shellInput ?: return@launch
                while (_connectionState.value == ConnectionState.Connected) {
                    val read = stream.read(buffer)
                    if (read == -1) {
                        Log.w(TAG, "Terminal stream returned EOF")
                        break
                    }
                    if (read > 0) {
                        processTerminalBytes(buffer, read)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Terminal reader crashed or stream closed", e)
            } finally {
                // Disconnected triggers
                val wasConnected = _connectionState.value == ConnectionState.Connected
                if (wasConnected) {
                    _connectionState.value = ConnectionState.Disconnected
                    _disconnectEvent.emit("Sesi SFTP Terputus!")
                }
            }
        }
    }

    /**
     * Process terminal bytes, filter ANSI characters, handle Backspace and Enter
     */
    private fun processTerminalBytes(bytes: ByteArray, length: Int) {
        val text = String(bytes, 0, length, Charsets.UTF_8)
        val cleanText = stripAnsi(text)

        synchronized(lock) {
            val currentLines = _terminalLines.value.toMutableList()
            if (currentLines.isEmpty()) {
                currentLines.add("")
            }

            var i = 0
            while (i < cleanText.length) {
                val c = cleanText[i]
                when (c) {
                    '\n' -> {
                        currentLines.add("")
                    }
                    '\r' -> {
                        // Carriage return - typically ignored if followed by \n, or we reset the last line 
                        // when single \r occurs. Let's just reset the current line if it's not followed by \n.
                        if (i + 1 < cleanText.length && cleanText[i + 1] != '\n') {
                            currentLines[currentLines.lastIndex] = ""
                        }
                    }
                    '\b' -> {
                        // Backspace support
                        val lastIdx = currentLines.lastIndex
                        val lastLine = currentLines[lastIdx]
                        if (lastLine.isNotEmpty()) {
                            currentLines[lastIdx] = lastLine.substring(0, lastLine.length - 1)
                        }
                    }
                    else -> {
                        val lastIdx = currentLines.lastIndex
                        currentLines[lastIdx] = currentLines[lastIdx] + c
                    }
                }
                i++
            }

            // Constrain terminal line count to prevent lag
            if (currentLines.size > 1200) {
                _terminalLines.value = currentLines.takeLast(1000)
            } else {
                _terminalLines.value = currentLines
            }
        }
    }

    /**
     * Clean ANSI color escape sequences
     */
    private fun stripAnsi(input: String): String {
        val ansiRegex = "(\\x1B\\[[?0-9;]*[a-zA-Z~]|\\x1B\\][0-9]*;.*?\\x07)".toRegex()
        return input.replace(ansiRegex, "")
    }

    /**
     * Disconnect the connection
     */
    fun disconnect() {
        scope.launch {
            disconnectInternal()
            _connectionState.value = ConnectionState.Disconnected
            _disconnectEvent.emit("Koneksi berhasil diputuskan.")
        }
    }

    private fun disconnectInternal() {
        terminalJob?.cancel()
        terminalJob = null
        try { shellChannel?.disconnect() } catch (e: Exception) {}
        try { shellInput?.close() } catch (e: Exception) {}
        try { shellOutput?.close() } catch (e: Exception) {}
        try { session?.disconnect() } catch (e: Exception) {}
        
        shellChannel = null
        shellInput = null
        shellOutput = null
        session = null
        activeProfile = null
        _rootFileNode.value = null
    }
}
