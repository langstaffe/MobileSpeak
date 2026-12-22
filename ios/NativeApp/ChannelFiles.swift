import SwiftUI
import UniformTypeIdentifiers
import UIKit

struct FileCacheState: Decodable, Equatable {
    var bytes: UInt64?
    var items: UInt64 = 0
    var status = "idle"
    var busy = false
    var error: String?
    var working: Bool { status == "loading" || status == "clearing" }
    var canClear: Bool { !busy && !working && bytes != nil && ((bytes ?? 0) > 0 || items > 0) }
}
struct ChannelFileEntry: Decodable, Equatable, Identifiable {
    var name: String
    var size: UInt64
    var timestamp: Int64
    var directory: Bool
    var icon: String
    var localPath: String?
    var id: String { name }
}
struct ChannelFileTransfer: Decodable, Equatable, Identifiable {
    var id: UInt64
    var server: String
    var channel: UInt64
    var path: String
    var name: String
    var upload: Bool
    var size: UInt64
    var transferred: UInt64
    var status: String
    var error: String?
    var localPath: String?
}
struct ChannelFilesState: Decodable, Equatable {
    var open = false
    var server: String?
    var channel: UInt64?
    var channelName: String?
    var path = "/"
    var sort = "name"
    var status = "idle"
    var error: String?
    var entries: [ChannelFileEntry] = []
    var transfers: [ChannelFileTransfer] = []
    var directoryToken: UInt64?
    var mutationPending: Bool?
    var mutationError: ChannelFileMutationError?
    var mutationBlockedNames: [String]?
    var canCreateDirectory: Bool?
    var canRename: Bool?
    var canDelete: Bool?
    func transfer(_ name: String) -> ChannelFileTransfer? { transfers.last { $0.path == path && $0.name == name } }
    func denies(_ operation: ChannelFileMutation) -> Bool {
        switch operation {
        case .createDirectory: canCreateDirectory == false
        case .rename: canRename == false
        case .delete: canDelete == false
        }
    }
    func allows(_ operation: ChannelFileMutation, name: String? = nil) -> Bool {
        mutationPending != true && name.map { mutationBlockedNames?.contains($0) != true } != false &&
            (status == "ready" || denies(operation))
    }
}
struct ChannelFileMutationError: Decodable, Equatable {
    let id: UInt64
    let code: String
}
struct ChannelFileTarget: Equatable {
    let server: String
    let channel: UInt64
    let path: String
    var directoryToken: UInt64? = nil
    var command: [String: Any] {
        var fields: [String: Any] = ["server": server, "channel": channel, "path": path, "directory": path]
        fields["directoryToken"] = directoryToken
        return fields
    }
}
enum ChannelFileMutation: String {
    case createDirectory = "create_directory", rename, delete
    var title: String {
        switch self {
        case .createDirectory: "files_create_folder"
        case .rename: "files_rename"
        case .delete: "action_delete"
        }
    }
    var denied: String {
        switch self {
        case .createDirectory: "files_create_denied"
        case .rename: "files_rename_denied"
        case .delete: "files_delete_denied"
        }
    }
}
private struct ChannelFileMutationPrompt: Equatable {
    let id = UUID()
    let target: ChannelFileTarget
    let operation: ChannelFileMutation
    let entry: ChannelFileEntry?
}
private struct ChannelFileAlerts: UIViewControllerRepresentable {
    enum Content: Equatable {
        case prompt(ChannelFileMutationPrompt)
        case notice(String)
    }
    let content: Content?
    let onClose: (Content, String?) -> Void

    func makeUIViewController(context: Context) -> Presenter { Presenter() }

    func updateUIViewController(_ controller: Presenter, context: Context) {
        controller.tint = UIColor(context.environment.appPalette.accent)
        controller.request = content
        controller.onClose = onClose
        controller.schedule()
    }

    static func dismantleUIViewController(_ controller: Presenter, coordinator: ()) {
        controller.request = nil
        controller.alert?.dismiss(animated: false)
    }

    @MainActor final class Presenter: UIViewController {
        var request: Content?
        var onClose: ((Content, String?) -> Void)?
        weak var alert: UIAlertController?
        var tint: UIColor? { didSet { alert?.view.tintColor = tint } }
        private var displayed: Content?
        private var dismissing = false

        override func viewDidAppear(_ animated: Bool) {
            super.viewDidAppear(animated)
            updateAlert()
        }

        func schedule() {
            DispatchQueue.main.async { [weak self] in self?.updateAlert() }
        }

        private func updateAlert() {
            guard !dismissing, request != displayed, viewIfLoaded?.window != nil else { return }
            if let alert, alert.presentingViewController != nil {
                dismissing = true
                let finished = { [weak self] in
                    guard let self else { return }
                    self.displayed = nil
                    self.dismissing = false
                    self.updateAlert()
                }
                if alert.isBeingDismissed, let transition = alert.transitionCoordinator {
                    if transition.animate(alongsideTransition: nil, completion: { _ in finished() }) { return }
                }
                alert.view.endEditing(true)
                alert.dismiss(animated: false, completion: finished)
                return
            }
            displayed = nil
            guard let request else { return }
            let controller: UIAlertController
            switch request {
            case .notice(let code):
                controller = UIAlertController(title: L10n.string("files_title"), message: fileError(code), preferredStyle: .alert)
                controller.addAction(UIAlertAction(title: L10n.string("action_close"), style: .cancel) { [weak self] _ in
                    self?.finish(request, input: nil)
                })
            case .prompt(let prompt):
                let deleting = prompt.operation == .delete
                let message: String? = if deleting, let entry = prompt.entry {
                    L10n.format("files_delete_confirm", entry.name)
                } else if prompt.operation == .rename, prompt.entry?.directory == false {
                    L10n.string("files_rename_concurrent")
                } else {
                    nil
                }
                controller = UIAlertController(title: L10n.string(prompt.operation.title), message: message, preferredStyle: .alert)
                let confirm = UIAlertAction(title: L10n.string(prompt.operation == .rename ? "action_save" : prompt.operation.title),
                    style: deleting ? .destructive : .default) { [weak self, weak controller] _ in
                    self?.finish(request, input: deleting ? "" : controller?.textFields?.first?.text)
                }
                if !deleting {
                    let original = prompt.entry?.name ?? ""
                    confirm.isEnabled = !original.isEmpty
                    controller.addTextField { [confirm] field in
                        field.text = original
                        field.placeholder = L10n.string("files_name")
                        field.autocorrectionType = .no
                        field.autocapitalizationType = .none
                        field.addAction(UIAction { [weak field, weak confirm] _ in
                            confirm?.isEnabled = field?.text?.isEmpty == false
                        }, for: .editingChanged)
                    }
                }
                controller.addAction(UIAlertAction(title: L10n.string("action_cancel"), style: .cancel) { [weak self] _ in
                    self?.finish(request, input: nil)
                })
                controller.addAction(confirm)
            }
            controller.view.tintColor = tint
            alert = controller
            displayed = request
            present(controller, animated: true)
        }

        private func finish(_ content: Content, input: String?) {
            guard request == content else { return }
            onClose?(content, input)
        }
    }
}

private struct ChannelFileToolbarWidth: PreferenceKey {
    static let defaultValue: CGFloat = 0
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = nextValue() }
}
// Live voice and network snapshots must not rebuild an open system menu.
struct ChannelFileSortMenu: View, Equatable {
    @Environment(\.appPalette) private var palette
    let client: Client
    let target: ChannelFileTarget?
    let sort: String
    let chromeSize: CGFloat
    let language: AppLanguage
    var compact = false

    static func == (lhs: Self, rhs: Self) -> Bool {
        lhs.client === rhs.client && lhs.target == rhs.target && lhs.sort == rhs.sort &&
            lhs.chromeSize == rhs.chromeSize && lhs.language == rhs.language && lhs.compact == rhs.compact
    }

    var body: some View {
        Menu {
            Button(L10n.string("files_sort_name")) { client.fileCommand("files_sort", fields: (target?.command ?? [:]).merging(["newest": false]) { _, new in new }) }
            Button(L10n.string("files_sort_newest")) { client.fileCommand("files_sort", fields: (target?.command ?? [:]).merging(["newest": true]) { _, new in new }) }
        } label: {
            HStack(spacing: 5) {
                AppIcon(name: "sort", size: 18)
                Text(L10n.string(sort == "newest" ? "files_sort_newest" : "files_sort_name")).font(.system(size: min(chromeSize, 18)))
                    .fixedSize(horizontal: !compact, vertical: true)
            }.frame(minWidth: 44, maxWidth: compact ? .infinity : nil, minHeight: 44).foregroundStyle(palette.accent)
        }.fixedSize(horizontal: !compact, vertical: false)
        .accessibilityIdentifier("files-sort")
    }
}
struct ChannelFileRowMenu: UIViewRepresentable, Equatable {
    @Environment(\.appPalette) private var palette
    let client: Client
    let entry: ChannelFileEntry
    let target: ChannelFileTarget?
    let language: AppLanguage
    var allowsRename = true
    var allowsDelete = true
    var manage: (ChannelFileMutation, ChannelFileEntry, ChannelFileTarget?) -> Void = { _, _, _ in }
    let showInfo: () -> Void

    static func == (lhs: Self, rhs: Self) -> Bool {
        lhs.entry.localPath == rhs.entry.localPath && lhs.hasSameActions(as: rhs)
    }

    private func hasSameActions(as other: Self) -> Bool {
        var entryWithoutCacheChange = entry
        entryWithoutCacheChange.localPath = other.entry.localPath
        return client === other.client && entryWithoutCacheChange == other.entry
            && target == other.target && language == other.language
            && allowsRename == other.allowsRename && allowsDelete == other.allowsDelete
    }

    func makeCoordinator() -> Coordinator { Coordinator() }

    func makeUIView(context: Context) -> UIButton {
        let button = UIButton(type: .system)
        if let image = UIImage(named: "Icon-more") {
            let bounds = CGRect(x: 0, y: 0, width: 22, height: 22)
            let scaled = UIGraphicsImageRenderer(size: bounds.size).image { _ in image.draw(in: bounds) }
            button.setImage(scaled.withRenderingMode(.alwaysTemplate), for: .normal)
        }
        button.showsMenuAsPrimaryAction = true
        if #available(iOS 16.0, *) { button.preferredMenuElementOrder = .fixed }
        return button
    }

    func updateUIView(_ button: UIButton, context: Context) {
        button.tintColor = UIColor(palette.text)
        context.coordinator.update(button, menu: self, palette: palette)
    }

    @MainActor final class Coordinator {
        private var displayed: ChannelFileRowMenu?
        private var colors: AppPalette?
        private var menuGeneration = 0

        func update(_ button: UIButton, menu: ChannelFileRowMenu, palette: AppPalette = Palette) {
            let previous = displayed
            displayed = menu
            // Download completion updates the cached path without changing the menu actions.
            guard previous?.hasSameActions(as: menu) != true || colors != palette else { return }
            colors = palette
            menuGeneration += 1
            let generation = menuGeneration
            button.accessibilityLabel = L10n.format("files_actions_for", menu.entry.name)
            func action(_ title: String, _ name: String, enabled: Bool = true, destructive: Bool = false,
                        perform: @escaping (ChannelFileRowMenu) -> Void) -> UIAction {
                AppMenu.action(L10n.string(title), icon: name, enabled: enabled, destructive: destructive, palette: palette) { [weak self] in
                    guard let self, self.menuGeneration == generation, let displayed = self.displayed else { return }
                    perform(displayed)
                }
            }
            var actions = menu.entry.directory ? [] : [
                action("files_download", "download") { $0.client.downloadChannelFile($0.entry, to: $0.target) },
                action("files_info", "info") { $0.showInfo() }
            ]
            actions.append(action("files_rename", "pencil", enabled: menu.allowsRename) { $0.manage(.rename, $0.entry, $0.target) })
            actions.append(action("action_delete", "trash", enabled: menu.allowsDelete, destructive: true) { $0.manage(.delete, $0.entry, $0.target) })
            button.menu = UIMenu(children: actions)
        }
    }
}
extension Client {
    var channelFileTarget: ChannelFileTarget? {
        guard connected, let server = channelFiles.server, let channel = channelFiles.channel else { return nil }
        return ChannelFileTarget(server: server, channel: channel, path: channelFiles.path, directoryToken: channelFiles.directoryToken)
    }
    @discardableResult func fileCommand(_ type: String, fields: [String: Any] = [:]) -> Bool {
        guard connected else { showFileError(.key("files_disconnected")); return false }
        channelFilesLocalError = nil
        var context = channelFileTarget?.command ?? [:]
        context["directory"] = channelFiles.path
        do { try send(context.merging(fields) { _, new in new }.merging(["type": type]) { _, new in new }); return true }
        catch { showFileError(error); return false }
    }
    func openChannelFiles() {
        guard connected, let server = state.serverId, let own = state.clients.first(where: { $0.id == state.ownClient }) else { return }
        fileCommand("files_open", fields: ["server": server, "channel": own.channel])
    }
    func downloadChannelFile(_ entry: ChannelFileEntry, to target: ChannelFileTarget?) {
        guard let target else { return }
        fileCommand("files_download", fields: target.command.merging(["name": entry.name]) { _, new in new })
    }
    func uploadChannelFile(_ url: URL, to target: ChannelFileTarget) async {
        guard !fileImporting && !fileCacheClearing && fileCache.status != "clearing" else {
            showFileError(.key("files_cache_busy")); return
        }
        fileImporting = true
        defer { fileImporting = false }
        let name = url.lastPathComponent
        guard !name.isEmpty, name != ".", name != "..", name.utf8.count <= 255,
              !name.contains(where: { $0 == "/" || $0 == "\\" || $0.unicodeScalars.contains(where: CharacterSet.controlCharacters.contains) }) else {
            showFileError(.key("files_invalid_path")); return
        }
        do {
            let source = try await Task.detached(priority: .utility) {
                let scoped = url.startAccessingSecurityScopedResource()
                defer { if scoped { url.stopAccessingSecurityScopedResource() } }
                let root = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
                    .appendingPathComponent("MobileSpeak/file-uploads", isDirectory: true)
                try FileManager.default.createDirectory(at: root, withIntermediateDirectories: true)
                let staged = root.appendingPathComponent(UUID().uuidString)
                do { try FileManager.default.copyItem(at: url, to: staged) }
                catch { try? FileManager.default.removeItem(at: staged); throw error }
                return staged
            }.value
            if !fileCommand("files_upload", fields: target.command.merging(["name": name, "source": source.path]) { _, new in new }) {
                try? FileManager.default.removeItem(at: source)
            }
        } catch { showFileError("files_choose_failed", error: error) }
    }
}

struct FileCacheSettings: View {
    @Environment(\.appPalette) private var palette
    @Environment(\.sizeCategory) private var sizeCategory
    @ObservedObject var client: Client
    @State private var confirming = false
    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(L10n.string("files_cache_storage")).font(.subheadline)
            Button { confirming = true } label: {
                Group {
                    if sizeCategory.isAccessibilityCategory {
                        VStack(alignment: .leading, spacing: 8) { cacheLabel; cacheSize }
                    } else {
                        HStack(spacing: 12) { cacheLabel; cacheSize }
                    }
                }.frame(minHeight: 48).padding(14).frame(maxWidth: .infinity, alignment: .leading)
                    .background(palette.card).clipShape(RoundedRectangle(cornerRadius: palette.cardRadius))
            }.buttonStyle(.plain).disabled(!client.fileCache.canClear || client.fileImporting || client.fileCachePending)
                .accessibilityIdentifier("clear-file-cache")
            if let message = client.fileCacheMessage {
                Text(message).font(.footnote).foregroundStyle(client.fileCache.error == nil ? palette.muted : palette.disconnect)
                    .accessibilityIdentifier("file-cache-result")
            }
            if client.fileCache.status == "failed" || (client.fileCache.bytes == nil && !client.fileCache.working) {
                Button(L10n.string("files_cache_reload")) { client.refreshFileCache() }.frame(minHeight: 44)
            }
        }
        .onAppear { client.refreshFileCache() }
        .onChange(of: client.fileCache.busy) { busy in if !busy { client.refreshFileCache() } }
        .onChange(of: client.fileImporting) { importing in if !importing { client.refreshFileCache() } }
        .alert(L10n.string("files_cache_confirm_title"), isPresented: $confirming) {
            Button(L10n.string("action_cancel"), role: .cancel) {}
            Button(L10n.string("files_cache_confirm_action"), role: .destructive) { client.clearFileCache() }
                .disabled(!client.fileCache.canClear || client.fileImporting || client.fileCachePending)
        } message: { Text(L10n.string("files_cache_confirm_message")) }
    }
    private var cacheLabel: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(L10n.string("files_cache_clear"))
            Text(L10n.string(client.fileImporting || client.fileCache.busy ? "files_cache_waiting" : "files_cache_subtitle"))
                .font(.footnote).foregroundStyle(palette.muted)
        }.frame(maxWidth: .infinity, alignment: .leading).fixedSize(horizontal: false, vertical: true)
    }
    @ViewBuilder private var cacheSize: some View {
        if client.fileCache.working || client.fileCachePending { ProgressView() }
        else { Text(client.fileCache.bytes.map { fileSize($0) } ?? "—").font(.callout).foregroundStyle(palette.muted).fixedSize() }
    }
}

private func fileError(_ value: String) -> String {
    value.hasPrefix("files_") ? L10n.string(value) : value
}
private func fileSize(_ size: UInt64) -> String { L10n.fileSize(size) }
private func fileDate(_ timestamp: Int64) -> String { L10n.fileDate(timestamp) }
private struct ChannelFileName: View {
    let name: String
    var body: some View {
        if let dot = name.lastIndex(of: "."), dot != name.startIndex, name[dot...].count <= 9 {
            HStack(spacing: 0) {
                Text(String(name[..<dot])).lineLimit(1).truncationMode(.tail)
                Text(String(name[dot...])).fixedSize(horizontal: true, vertical: false)
            }.font(.body).accessibilityElement(children: .ignore).accessibilityLabel(name)
        } else { Text(name).font(.body).lineLimit(1).truncationMode(.middle) }
    }
}
private struct FileIcon: View {
    var name: String
    @ScaledMetric private var size: CGFloat = 24
    var body: some View { AppIcon(name: name, size: min(size, 32)) }
}
private struct ChannelFileAction: Identifiable {
    let url: URL
    let share: Bool
    var id: String { url.path + (share ? ":share" : ":open") }
}
struct ChannelFilesDrawer: View {
    @Environment(\.appPalette) private var palette
    @Environment(\.sizeCategory) private var sizeCategory
    @ObservedObject var client: Client
    var presentation: ChannelFilesState? = nil
    var presentationError: String? = nil
    @State private var info: ChannelFileEntry?
    @State private var choosing = false
    @State private var uploadTarget: ChannelFileTarget?
    @State private var preparing = false
    @State private var fileAction: ChannelFileAction?
    @State private var mutationPrompt: ChannelFileMutationPrompt?
    @State private var mutationNotice: String?
    @State private var directoryWidth: CGFloat = 0
    @ScaledMetric(relativeTo: .headline) private var titleSize: CGFloat = 17
    @ScaledMetric(relativeTo: .callout) private var actionSize: CGFloat = 14
    @ScaledMetric(relativeTo: .caption) private var chromeSize: CGFloat = 12
    private var files: ChannelFilesState { presentation ?? client.channelFiles }
    var body: some View {
        let language = AppLanguage.resolve(L10n.language)
        let target = client.connected ? files.server.flatMap { server in files.channel.map {
            ChannelFileTarget(server: server, channel: $0, path: files.path, directoryToken: files.directoryToken)
        } } : nil
        let canRefresh = target != nil && files.status != "loading" && client.connected
        let back = Button {
            if info != nil { info = nil } else { client.fileCommand("files_back", fields: target?.command ?? [:]) }
        } label: {
            HStack(spacing: 2) { AppIcon(name: "chevron-right", size: 18).scaleEffect(x: -1, y: 1); Text(L10n.string("action_back")) }
                .frame(minWidth: 64, minHeight: 44).foregroundStyle(palette.accent)
        }.fixedSize(horizontal: true, vertical: false).accessibilityIdentifier("files-back")
        let title = VStack(spacing: 2) {
            Text(L10n.string("files_title")).font(.system(size: min(titleSize, 22), weight: .semibold))
            Text(files.channelName ?? "").font(.system(size: min(chromeSize, 16))).foregroundStyle(palette.muted).lineLimit(1)
        }.frame(maxWidth: .infinity)
        let upload = Button { uploadTarget = target; choosing = uploadTarget != nil } label: {
            HStack(spacing: 4) { AppIcon(name: "upload", size: 18); Text(L10n.string("files_upload")) }
                .frame(minWidth: 64, minHeight: 44).foregroundStyle(palette.accent)
        }.fixedSize(horizontal: true, vertical: false)
            .disabled(files.status != "ready" || preparing || !client.connected).accessibilityIdentifier("files-upload")
        return VStack(spacing: 0) {
            Group {
                if sizeCategory.isAccessibilityCategory {
                    VStack(spacing: 4) {
                        HStack { back; Spacer(minLength: 8); upload }
                        title
                    }
                } else {
                    HStack(spacing: 4) { back; title; upload }
                }
            }.font(.system(size: min(actionSize, 20))).padding(.horizontal, 8)
            Group {
                if directoryWidth >= directoryToolbarMinimumWidth {
                    HStack(spacing: 6) {
                        directoryPath.frame(minWidth: 48)
                        directoryActions(target: target, canRefresh: canRefresh, language: language, compact: false)
                    }
                } else {
                    VStack(alignment: .leading, spacing: 0) {
                        directoryPath
                        directoryActions(target: target, canRefresh: canRefresh, language: language, compact: true)
                    }
                }
            }.background(GeometryReader { proxy in
                Color.clear.preference(key: ChannelFileToolbarWidth.self, value: proxy.size.width)
            }).onPreferenceChange(ChannelFileToolbarWidth.self) { directoryWidth = $0 }
                .padding(.horizontal, 14)
            Divider().overlay(palette.border)
            ScrollView {
                LazyVStack(spacing: 0) {
                    if preparing { ProgressView(L10n.string("files_staging")).padding() }
                    if let error = (presentation == nil ? client.channelFilesLocalError : presentationError) ?? files.error.map(fileError) {
                        Text(error).font(.callout).foregroundStyle(palette.disconnect).frame(maxWidth: .infinity, alignment: .leading).padding()
                    }
                    if let info { information(info, target: target) }
                    else {
                        ForEach(files.transfers.filter { task in task.path == files.path && task.upload && (files.status != "ready" || !files.entries.contains(where: { e in e.name == task.name })) }) { task in
                            VStack(alignment: .leading, spacing: 5) {
                                HStack { FileIcon(name: "upload"); Text(task.name).lineLimit(1).truncationMode(.middle); Spacer() }
                                transferStatus(task)
                            }.padding(14)
                        }
                        if files.status == "loading" { ProgressView(L10n.string("files_loading")).padding(24) }
                        else if files.status == "failed" {
                            AppIcon(name: "error", size: 32).foregroundStyle(palette.disconnect).padding(.top, 24)
                            Text(L10n.string("files_load_failed")).padding(8)
                            Button(L10n.string("files_reload")) { client.fileCommand("files_list", fields: target?.command ?? [:]) }.frame(minHeight: 44).disabled(!canRefresh)
                                .accessibilityIdentifier("files-refresh-retry")
                        } else if files.status == "ready" && files.entries.isEmpty {
                            AppIcon(name: "folder", size: 40).foregroundStyle(palette.muted).padding(.top, 24)
                            Text(L10n.string("files_empty")).foregroundStyle(palette.muted).padding(8)
                        }
                        ForEach(files.entries) { entry in row(entry, target: target, language: language) }
                    }
                }
            }.accessibilityIdentifier("channel-files-list")
        }
        .onChange(of: target) { _ in info = nil; mutationPrompt = nil; mutationNotice = nil }
        .onChange(of: files.open) { _ in info = nil; mutationPrompt = nil; mutationNotice = nil }
        .onChange(of: files.mutationError) { error in
            if let error, files.open, target == client.channelFileTarget { mutationNotice = error.code }
        }
        .background(ChannelFileAlerts(content: visibleFileAlert) { content, input in
            switch content {
            case .notice:
                mutationNotice = nil
            case .prompt(let prompt):
                mutationPrompt = nil
                if let input { submitMutation(prompt, name: input) }
            }
        }.frame(width: 0, height: 0).accessibilityHidden(true))
        .fileImporter(isPresented: $choosing, allowedContentTypes: [.item], allowsMultipleSelection: false) { result in
            guard let target = uploadTarget else { return }
            switch result {
            case .success(let urls): if let url = urls.first { preparing = true; Task { await client.uploadChannelFile(url, to: target); preparing = false } }
            case .failure(let error): client.showFileError("files_choose_failed", error: error)
            }
        }
        .sheet(item: $fileAction) { action in
            if action.share { ChannelFileShare(url: action.url, onClose: { fileAction = nil }) }
            else { ChannelFileOpen(url: action.url, onFailure: { client.showFileError(.key("files_choose_failed")) }, onClose: { fileAction = nil }) }
        }
    }
    private var visibleFileAlert: ChannelFileAlerts.Content? {
        if let mutationNotice { return .notice(mutationNotice) }
        if let mutationPrompt, files.open, mutationPrompt.target == client.channelFileTarget {
            return .prompt(mutationPrompt)
        }
        return nil
    }
    private var directoryToolbarMinimumWidth: CGFloat {
        let font = UIFont.systemFont(ofSize: min(chromeSize, 18))
        let labels = ["files_create_folder", "files_reload", files.sort == "newest" ? "files_sort_newest" : "files_sort_name"]
        return labels.reduce(66) { width, key in
            width + max(48, ceil((L10n.string(key) as NSString).size(withAttributes: [.font: font]).width) + 32)
        }
    }
    private var directoryPath: some View {
        HStack(spacing: 6) {
            AppIcon(name: "folder", size: 18).foregroundStyle(palette.muted)
            Text(files.path).font(.system(size: min(chromeSize, 18))).lineLimit(1)
                .truncationMode(.middle).frame(maxWidth: .infinity, alignment: .leading)
        }
    }
    private func directoryActions(target: ChannelFileTarget?, canRefresh: Bool, language: AppLanguage, compact: Bool) -> some View {
        HStack(spacing: 6) {
            Button { beginMutation(.createDirectory, entry: nil, target: target) } label: {
                directoryActionLabel("files_create_folder", icon: "plus", compact: compact)
            }.fixedSize(horizontal: !compact, vertical: false)
                .disabled(target?.directoryToken == nil || !files.open || !files.allows(.createDirectory))
                .accessibilityIdentifier("files-create-folder")
            Button { client.fileCommand("files_list", fields: target?.command ?? [:]) } label: {
                directoryActionLabel("files_reload", icon: "refresh", compact: compact)
            }.fixedSize(horizontal: !compact, vertical: false).disabled(!canRefresh).accessibilityIdentifier("files-refresh")
            ChannelFileSortMenu(client: client, target: target, sort: files.sort, chromeSize: chromeSize, language: language, compact: compact)
                .equatable()
        }
    }
    private func directoryActionLabel(_ title: String, icon: String, compact: Bool) -> some View {
        HStack(spacing: 5) {
            AppIcon(name: icon, size: 18)
            Text(L10n.string(title)).font(.system(size: min(chromeSize, 18)))
                .fixedSize(horizontal: !compact, vertical: true)
        }.frame(minWidth: 44, maxWidth: compact ? .infinity : nil, minHeight: 44)
            .padding(.horizontal, 4).foregroundStyle(palette.accent).contentShape(Rectangle())
    }
    private func beginMutation(_ operation: ChannelFileMutation, entry: ChannelFileEntry?, target: ChannelFileTarget?) {
        guard let target, target.directoryToken != nil, target == client.channelFileTarget,
              client.channelFiles.open, client.channelFiles.allows(operation, name: entry?.name) else { return }
        if client.channelFiles.denies(operation) {
            mutationNotice = operation.denied
        } else {
            mutationPrompt = ChannelFileMutationPrompt(target: target, operation: operation, entry: entry)
        }
    }
    private func submitMutation(_ prompt: ChannelFileMutationPrompt, name: String) {
        guard client.channelFiles.open, prompt.target == client.channelFileTarget else { return }
        var fields = prompt.target.command
        fields["operation"] = prompt.operation.rawValue
        fields["name"] = prompt.entry?.name ?? name
        if prompt.operation == .rename { fields["newName"] = name }
        client.fileCommand("files_mutate", fields: fields)
    }
    @ViewBuilder private func row(_ entry: ChannelFileEntry, target: ChannelFileTarget?, language: AppLanguage) -> some View {
        HStack(spacing: 12) {
            Button {
                if entry.directory {
                    client.fileCommand("files_list", fields: (target?.command ?? [:]).merging(["path": target?.path == "/" ? "/\(entry.name)" : "\(target?.path ?? "/")/\(entry.name)"]) { _, new in new })
                } else { info = entry }
            } label: {
                HStack(spacing: 12) {
                    FileIcon(name: entry.icon).foregroundStyle(palette.muted)
                    VStack(alignment: .leading, spacing: 5) {
                        ChannelFileName(name: entry.name).foregroundStyle(palette.icon)
                        Text(L10n.format("%@ · %@", fileSize(entry.size), fileDate(entry.timestamp))).font(.caption).foregroundStyle(palette.muted)
                    }.frame(maxWidth: .infinity, alignment: .leading)
                    if entry.directory { AppIcon(name: "chevron-right", size: 18).foregroundStyle(palette.muted) }
                }.frame(minHeight: 64).contentShape(Rectangle())
            }.buttonStyle(.plain).accessibilityLabel((entry.directory ? L10n.string("files_folder") + ": " : "") + entry.name)
            ChannelFileRowMenu(client: client, entry: entry, target: target, language: language,
                allowsRename: target?.directoryToken != nil && files.allows(.rename, name: entry.name),
                allowsDelete: target?.directoryToken != nil && files.allows(.delete, name: entry.name),
                manage: { beginMutation($0, entry: $1, target: $2) }) { [selection = $info] in
                selection.wrappedValue = entry
            }.equatable().frame(width: 44, height: 44)
        }.padding(.horizontal, 14)
        .overlay(alignment: .bottom) { Divider().overlay(palette.border) }
        if let task = files.transfer(entry.name) { transferStatus(task).padding(.horizontal, 14).padding(.vertical, 5) }
        else if let local = entry.localPath { downloaded(local).padding(.horizontal, 14) }
    }
    @ViewBuilder private func transferStatus(_ task: ChannelFileTransfer) -> some View {
        if task.status == "running" {
            VStack(alignment: .leading, spacing: 4) {
                ProgressView(value: task.size > 0 ? Double(task.transferred) / Double(task.size) : 0)
                Text(L10n.format("%@ · %@ / %@", L10n.string(task.upload ? "files_upload" : "files_download"), fileSize(task.transferred), fileSize(task.size))).font(.caption).foregroundStyle(palette.muted)
            }
        } else if task.status == "failed" {
            VStack(alignment: .leading) {
                Label { Text(fileError(task.error ?? "files_failed")).font(.caption) } icon: { AppIcon(name: "error", size: 16) }.foregroundStyle(palette.disconnect)
                Button(L10n.string("files_retry")) { client.fileCommand("files_retry", fields: ["id": task.id]) }.frame(minHeight: 44).disabled(!client.connected)
            }
        } else if !task.upload, let path = task.localPath { downloaded(path) }
        else { Label { Text(L10n.string("files_complete")).font(.caption) } icon: { AppIcon(name: "checkmark", size: 16) }.foregroundStyle(palette.green) }
    }
    private func downloaded(_ path: String) -> some View {
        HStack {
            Label { Text(L10n.string("files_downloaded")).font(.caption) } icon: { AppIcon(name: "checkmark", size: 16) }.foregroundStyle(palette.green)
            Spacer()
            Button(L10n.string("files_open")) { fileAction = ChannelFileAction(url: URL(fileURLWithPath: path), share: false) }.frame(minWidth: 44, minHeight: 44)
            Button { fileAction = ChannelFileAction(url: URL(fileURLWithPath: path), share: true) } label: { AppIcon(name: "share", size: 20).frame(width: 44, height: 44) }.accessibilityLabel(L10n.string("files_share"))
        }
    }
    private func information(_ entry: ChannelFileEntry, target: ChannelFileTarget?) -> some View {
        VStack(alignment: .leading, spacing: 16) {
            FileIcon(name: entry.icon).foregroundStyle(palette.muted)
            Text(entry.name).font(.headline).textSelection(.enabled).fixedSize(horizontal: false, vertical: true)
            metadata("files_type", URL(fileURLWithPath: entry.name).pathExtension.isEmpty ? L10n.string("files_file") : URL(fileURLWithPath: entry.name).pathExtension.uppercased())
            metadata("files_size", fileSize(entry.size))
            metadata("files_time", fileDate(entry.timestamp))
            metadata("files_location", files.path)
            Button { client.downloadChannelFile(entry, to: target) } label: {
                HStack { AppIcon(name: "download", size: 20); Text(L10n.string("files_download")) }.frame(minHeight: 44)
            }.disabled(files.transfer(entry.name)?.status == "running")
            if let task = files.transfer(entry.name) { transferStatus(task) }
            else if let local = files.entries.first(where: { $0.name == entry.name })?.localPath { downloaded(local) }
        }.frame(maxWidth: .infinity, alignment: .leading).padding(16)
    }
    private func metadata(_ key: String, _ value: String) -> some View {
        VStack(alignment: .leading, spacing: 4) { Text(L10n.string(key)).font(.caption).foregroundStyle(palette.muted); Text(value).font(.callout).textSelection(.enabled) }
    }
}
private struct ChannelFileShare: UIViewControllerRepresentable {
    let url: URL
    let onClose: () -> Void
    func makeUIViewController(context: Context) -> UIActivityViewController {
        let controller = UIActivityViewController(activityItems: [url], applicationActivities: nil)
        controller.completionWithItemsHandler = { _, _, _, _ in onClose() }
        return controller
    }
    func updateUIViewController(_ controller: UIActivityViewController, context: Context) {}
}
// The system document menu offers installed apps; the client has no embedded preview.
private struct ChannelFileOpen: UIViewControllerRepresentable {
    let url: URL
    let onFailure: () -> Void
    let onClose: () -> Void
    func makeUIViewController(context: Context) -> ChannelFileOpenController { ChannelFileOpenController(url: url, onFailure: onFailure, onClose: onClose) }
    func updateUIViewController(_ controller: ChannelFileOpenController, context: Context) {}
    static func dismantleUIViewController(_ controller: ChannelFileOpenController, coordinator: ()) { controller.stopPresentation() }
}
private final class ChannelFileOpenController: UIViewController, UIDocumentInteractionControllerDelegate {
    private let document: UIDocumentInteractionController
    private var presented = false
    private let onFailure: () -> Void
    private let onClose: () -> Void
    init(url: URL, onFailure: @escaping () -> Void, onClose: @escaping () -> Void) {
        document = UIDocumentInteractionController(url: url); self.onFailure = onFailure; self.onClose = onClose
        super.init(nibName: nil, bundle: nil); document.delegate = self
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        guard !presented else { return }; presented = true
        if !document.presentOpenInMenu(from: view.bounds, in: view, animated: true) { onFailure(); onClose() }
    }
    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        var ancestor: UIViewController? = self
        while let controller = ancestor {
            if controller.isBeingDismissed {
                // Interactive dismissal may cancel; dismantle cleans up a completed one.
                if controller.transitionCoordinator?.isInteractive != true { stopPresentation() }
                break
            }
            ancestor = controller.parent
        }
    }
    func documentInteractionControllerDidDismissOpenInMenu(_ controller: UIDocumentInteractionController) { onClose() }
    func stopPresentation() {
        // A sheet dismissed while opening must not present its document menu later.
        presented = true
        document.delegate = nil
        document.dismissMenu(animated: false)
    }
}
