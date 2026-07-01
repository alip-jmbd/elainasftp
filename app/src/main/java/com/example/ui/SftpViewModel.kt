package com.example.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FileNode
import com.example.data.SftpDatabase
import com.example.data.SftpProfile
import com.example.data.SftpProfileRepository
import com.example.service.SshService
import com.example.ssh.ConnectionState
import com.example.ssh.SshManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class Screen {
    PROFILE_LIST,
    TERMINAL
}

class SftpViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: SftpProfileRepository
    val profiles: StateFlow<List<SftpProfile>>

    // Connection states from manager
    val connectionState: StateFlow<ConnectionState> = SshManager.connectionState
    val terminalLines: StateFlow<List<String>> = SshManager.terminalLines
    val rootFileNode: StateFlow<FileNode?> = SshManager.rootFileNode

    // Active screen navigation
    var currentScreen by mutableStateOf(Screen.PROFILE_LIST)
        private set

    // Sidebar drawer visibility
    var isSidebarOpen by mutableStateOf(false)

    // Code Editor State
    var activeEditorFile by mutableStateOf<String?>(null)
    var activeEditorContent by mutableStateOf("")
    var isEditorLoading by mutableStateOf(false)
    var isEditorSaving by mutableStateOf(false)

    // Toast/Alert popup state
    private val _uiAlert = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val uiAlert = _uiAlert.asSharedFlow()

    // Profile editing form states
    var showProfileDialog by mutableStateOf(false)
    var editingProfile by mutableStateOf<SftpProfile?>(null)

    // File creation dialog states
    var showCreateDialog by mutableStateOf(false)
    var createParentPath by mutableStateOf("")
    var createIsFolder by mutableStateOf(false)

    init {
        val database = SftpDatabase.getDatabase(application)
        repository = SftpProfileRepository(database.sftpProfileDao())
        profiles = repository.allProfiles.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        // Forward disconnect alerts from SshManager to UI
        viewModelScope.launch {
            SshManager.disconnectEvent.collect { message ->
                _uiAlert.emit(message)
                if (message == "Sesi SFTP Terputus!") {
                    // Navigate back to profile list on unexpected disconnection
                    currentScreen = Screen.PROFILE_LIST
                    isSidebarOpen = false
                    activeEditorFile = null
                }
            }
        }
    }

    fun navigateTo(screen: Screen) {
        currentScreen = screen
    }

    /**
     * Connect to an SFTP server
     */
    fun connectToProfile(context: Context, profile: SftpProfile) {
        viewModelScope.launch {
            // Update last connected timestamp
            val updatedProfile = profile.copy(lastConnected = System.currentTimeMillis())
            repository.insert(updatedProfile)

            // Trigger connection
            SshManager.connect(updatedProfile) { success ->
                if (success) {
                    // Start service to preserve session
                    SshService.startService(context)
                    currentScreen = Screen.TERMINAL
                }
            }
        }
    }

    /**
     * Disconnect active session
     */
    fun disconnectProfile(context: Context) {
        SshManager.disconnect()
        SshService.stopService(context)
        currentScreen = Screen.PROFILE_LIST
        isSidebarOpen = false
        activeEditorFile = null
    }

    /**
     * Send command to terminal
     */
    fun sendTerminalCommand(command: String) {
        SshManager.sendTerminalInput(command)
    }

    /**
     * Toggle directory tree node
     */
    fun toggleDirectory(node: FileNode) {
        SshManager.toggleDirectory(node)
    }

    /**
     * Open file in VS Code style editor
     */
    fun openFileInEditor(node: FileNode) {
        if (node.isDirectory) return
        
        viewModelScope.launch {
            isEditorLoading = true
            isSidebarOpen = false // Close sidebar on open file
            try {
                val content = SshManager.readFileContent(node.path)
                activeEditorContent = content
                activeEditorFile = node.path
            } catch (e: Exception) {
                _uiAlert.emit("Gagal membaca file: ${e.localizedMessage}")
            } finally {
                isEditorLoading = false
            }
        }
    }

    /**
     * Save currently edited file content back to server
     */
    fun saveActiveFile() {
        val path = activeEditorFile ?: return
        viewModelScope.launch {
            isEditorSaving = true
            try {
                SshManager.saveFileContent(path, activeEditorContent)
                _uiAlert.emit("File berhasil disimpan!")
            } catch (e: Exception) {
                _uiAlert.emit("Gagal menyimpan file: ${e.localizedMessage}")
            } finally {
                isEditorSaving = false
            }
        }
    }

    /**
     * Close file editor
     */
    fun closeEditor() {
        activeEditorFile = null
        activeEditorContent = ""
    }

    /**
     * Profile database operations
     */
    fun saveProfile(profile: SftpProfile) {
        viewModelScope.launch {
            repository.insert(profile)
            showProfileDialog = false
            editingProfile = null
        }
    }

    fun deleteProfile(profile: SftpProfile) {
        viewModelScope.launch {
            repository.delete(profile)
        }
    }

    /**
     * File Manager additions/deletions
     */
    fun openCreateDialog(parentPath: String, isFolder: Boolean) {
        createParentPath = parentPath
        createIsFolder = isFolder
        showCreateDialog = true
    }

    fun executeCreate(name: String) {
        if (name.isBlank()) return
        SshManager.createRemoteItem(createParentPath, name, createIsFolder) {
            viewModelScope.launch { _uiAlert.emit("${if (createIsFolder) "Folder" else "File"} berhasil dibuat") }
        }
        showCreateDialog = false
    }

    fun deleteRemoteItem(node: FileNode) {
        SshManager.deleteRemoteItem(node.path, node.isDirectory) {
            viewModelScope.launch { _uiAlert.emit("${node.name} berhasil dihapus") }
        }
    }
}
