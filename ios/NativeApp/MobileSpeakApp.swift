import SwiftUI
import AVFoundation
import UIKit
import UserNotifications
import PhotosUI
import ImageIO
import UniformTypeIdentifiers

// Keep native menu presentation and coordinator lifetimes at the call site.
@MainActor enum AppMenu {
    static func action(_ title: String, icon: String, enabled: Bool = true, destructive: Bool = false,
                       palette: AppPalette = Palette, tint: UIColor? = nil, perform: @escaping () -> Void) -> UIAction {
        var attributes: UIMenuElement.Attributes = destructive ? .destructive : []
        if !enabled { attributes.insert(.disabled) }
        let color = tint ?? UIColor(destructive ? palette.disconnect : palette.accent)
        let image = AppIcon.source(icon, palette: palette)?.withTintColor(
            enabled ? color : UIColor(palette.muted), renderingMode: .alwaysOriginal)
        return UIAction(title: title, image: image, attributes: attributes) { _ in perform() }
    }
}

struct AppIcon: View {
    @Environment(\.appPalette) private var palette

    // App asset keys that differ from their SF Symbol names.
    static func symbol(_ name: String, palette: AppPalette) -> String? {
        if name == "navigation-back" { return "chevron.backward" }
        guard palette.glass else { return nil }
        switch name {
        case "off", "channel-chat", "afk", "drawer-handle", "server-events": return nil
        case "channels": return "number"
        case "members": return "person.2.fill"
        case "settings": return "gearshape.fill"
        case "send": return "arrow.up"
        case "arrow-down": return "arrow.down"
        case "panel-left": return "sidebar.leading"
        case "mic-on": return "mic.fill"
        case "mic-off": return "mic.slash.fill"
        case "speaker-on": return "speaker.wave.2.fill"
        case "speaker-off": return "speaker.slash.fill"
        case "avatar-placeholder": return "person.fill"
        case "member-block": return "person.slash"
        case "member-unblock":
            if #available(iOS 27, *) { return "person.badge.checkmark" }
            return "person.fill.checkmark"
        case "poke": return "hand.tap"
        case "member-report": return "exclamationmark.triangle"
        case "more": return "ellipsis"
        case "sort": return "arrow.up.arrow.down"
        case "channel-reorder-handle": return "line.3.horizontal"
        case "chevron-right": return "chevron.right"
        case "chevrons-up-down": return "chevron.up.chevron.down"
        case "error": return "exclamationmark.circle"
        case "file": return "doc"
        case "file-text": return "doc.text"
        case "file-image": return "photo"
        case "file-audio": return "music.note"
        case "file-archive": return "doc.zipper"
        case "upload": return "arrow.up.doc"
        case "download": return "arrow.down.doc"
        case "share": return "square.and.arrow.up"
        case "refresh": return "arrow.clockwise"
        case "info": return "info.circle"
        default: return name
        }
    }

    static func source(_ name: String, palette: AppPalette) -> UIImage? {
        if let symbol = symbol(name, palette: palette) {
            return UIImage(systemName: symbol)
        }
        return UIImage(named: "Icon-" + name)
    }

    static func moreButtonImage(size: CGFloat, palette: AppPalette) -> UIImage? {
        guard let image = source("more", palette: palette) else { return nil }
        if image.isSymbolImage {
            return image.applyingSymbolConfiguration(.init(pointSize: size, weight: .semibold))
        }
        let bounds = CGRect(x: 0, y: 0, width: size, height: size)
        return UIGraphicsImageRenderer(size: bounds.size).image { _ in
            image.draw(in: bounds)
        }.withRenderingMode(.alwaysTemplate)
    }

    let name: String
    var size: CGFloat? = nil
    var originalTint: UIColor?
    @ScaledMetric private var bodySize: CGFloat

    init(name: String, size: CGFloat? = nil, scaledSize: CGFloat = 17, relativeTo: Font.TextStyle = .body, originalTint: UIColor? = nil) {
        self.name = name
        self.size = size
        self.originalTint = originalTint
        _bodySize = ScaledMetric(wrappedValue: scaledSize, relativeTo: relativeTo)
    }

    private var image: Image {
        if let originalTint, let source = Self.source(name, palette: palette) {
            return Image(uiImage: source.withTintColor(originalTint, renderingMode: .alwaysOriginal))
        }
        if let symbol = Self.symbol(name, palette: palette) {
            return Image(systemName: symbol).renderingMode(.template)
        }
        return Image(decorative: "Icon-" + name).renderingMode(.template)
    }

    var body: some View {
        let side = size ?? bodySize
        Group {
            if name == "navigation-back" {
                image.font(.system(size: side, weight: .semibold))
            } else if palette.glass && name == "send" {
                image.font(.system(size: 18, weight: .bold))
            } else {
                image.resizable().scaledToFit()
            }
        }
        .frame(width: side, height: side)
        .accessibilityHidden(true)
    }
}

extension NetworkGrade {
    var packetLossColor: Color { Palette.network(self, loss: true) }
    var color: Color { Palette.network(self) }
}

private struct NetworkPanelHeightKey: PreferenceKey {
    static let defaultValue: CGFloat = 0
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = max(value, nextValue()) }
}

// Shared core owns all sampling, grades and scale; this view only draws its snapshot.
struct NetworkQualityPanel: View {
    @Environment(\.appPalette) private var palette
    var quality: NetworkQuality = NetworkQuality()
    // Include language in the view's inputs even when the network snapshot stays unchanged.
    var language: AppLanguage = AppLanguage.resolve(L10n.language)
    @ScaledMetric(relativeTo: .body) private var valueSize: CGFloat = 16
    @ScaledMetric(relativeTo: .caption) private var labelSize: CGFloat = 12
    let panelWidth: CGFloat

    // The 30 bars need 60 pt regardless of text size. Only the tick labels scale.
    private var numbersWidth: CGFloat { ceil(123 * max(1, valueSize / 16, labelSize / 12)) }
    private var axisSize: CGFloat { min(labelSize, 16) }
    private var stacked: Bool {
        panelWidth - 24 < numbersWidth + 60 + ceil(56 * max(1, axisSize / 12))
    }
    private var numbers: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(L10n.string("network_latency")).font(.system(size: labelSize))
            (Text(quality.latencyText).foregroundColor(palette.network(quality.rttGrade))
                + Text(" " + L10n.millisecondsUnit + " ± ").foregroundColor(palette.muted)
                + Text(quality.deviationText).foregroundColor(palette.network(quality.deviationGrade)))
                .font(.system(size: valueSize, weight: .semibold)).monospacedDigit().fixedSize(horizontal: false, vertical: true)
            (Text(L10n.string("network_packet_loss") + " " + L10n.percentPrefix).foregroundColor(palette.muted)
                + Text(quality.lossText).foregroundColor(palette.network(quality.packetLossGrade, loss: true))
                + Text(L10n.percentSuffix).foregroundColor(palette.muted))
                .font(.system(size: labelSize)).monospacedDigit().fixedSize(horizontal: false, vertical: true)
        }.foregroundStyle(palette.muted)
            .accessibilityElement(children: .ignore).accessibilityLabel(quality.accessibilitySummary)
    }
    var chart: some View {
        Canvas { context, size in
            let font = Font.system(size: axisSize).monospacedDigit()
            let upper = context.resolve(Text(quality.axisText + " " + L10n.millisecondsUnit).font(font).foregroundColor(palette.muted))
            let middle = context.resolve(Text(quality.midAxisText + " " + L10n.millisecondsUnit).font(font).foregroundColor(palette.muted))
            let upperSize = upper.measure(in: size)
            let middleSize = middle.measure(in: size)
            let labelWidth = max(upperSize.width, middleSize.width)
            let left = labelWidth + 8
            let plotWidth = max(0, size.width - left)
            let top = upperSize.height / 2
            let baseline = max(top, size.height - 1)
            let height = baseline - top
            for fraction in [CGFloat(0), 0.5, 1] {
                let y = top + height * fraction
                var line = Path(); line.move(to: CGPoint(x: left, y: y)); line.addLine(to: CGPoint(x: size.width, y: y))
                context.stroke(line, with: .color(palette.muted.opacity(0.25)), lineWidth: 0.5)
            }
            context.draw(upper, at: CGPoint(x: labelWidth, y: top), anchor: .trailing)
            context.draw(middle, at: CGPoint(x: labelWidth, y: top + height / 2), anchor: .trailing)
            let step = plotWidth / 30
            let gap = min(2, step * 0.25)
            for sample in quality.samples where sample.second <= quality.nowSecond && quality.nowSecond - sample.second < 30 {
                let index = 29 - CGFloat(quality.nowSecond - sample.second)
                let barHeight = max(1, height * CGFloat(sample.rttMs / quality.axisMaxMs))
                let rect = CGRect(x: left + index * step + gap / 2, y: baseline - barHeight, width: max(0, step - gap), height: barHeight)
                // Round only the top corners; keep the baseline flat.
                let radius = min(1.5, rect.width / 2, barHeight / 2)
                let path = Path(UIBezierPath(roundedRect: rect, byRoundingCorners: [.topLeft, .topRight], cornerRadii: CGSize(width: radius, height: radius)).cgPath)
                let shading: GraphicsContext.Shading
                if let p = sample.packetLossFraction, let lossGrade = sample.packetLossGrade, p > 0 {
                    if p == 1 {
                        shading = .color(palette.network(lossGrade, loss: true))
                    } else {
                        let t = 1 - p
                        shading = .linearGradient(Gradient(stops: [
                            .init(color: palette.network(sample.grade), location: 0),
                            .init(color: palette.network(sample.grade), location: t),
                            .init(color: palette.network(lossGrade, loss: true), location: t),
                            .init(color: palette.network(lossGrade, loss: true), location: 1)
                        ]), startPoint: CGPoint(x: rect.midX, y: rect.minY), endPoint: CGPoint(x: rect.midX, y: rect.maxY))
                    }
                } else {
                    shading = .color(palette.network(sample.grade))
                }
                context.fill(path, with: shading)
            }
        }.accessibilityElement(children: .ignore)
            .accessibilityLabel(L10n.string("network_chart"))
            .accessibilityValue(quality.chartAccessibilitySummary)
    }
    var body: some View {
        VStack(spacing: 12) {
            if stacked {
                numbers.frame(maxWidth: .infinity, alignment: .leading)
                chart.frame(height: 64)
            } else {
                HStack(alignment: .top, spacing: 0) {
                    numbers.frame(width: numbersWidth, alignment: .leading)
                    chart.frame(maxWidth: .infinity)
                }
                .fixedSize(horizontal: false, vertical: true)
            }
        }.padding(.horizontal, 12).padding(.vertical, 12)
            .environment(\.locale, language.locale)
            .background(GeometryReader { proxy in
                Color.clear.preference(key: NetworkPanelHeightKey.self,
                                       value: panelWidth > 24 ? proxy.size.height : 0)
            })
            .accessibilityIdentifier("network-quality")
    }
}

struct AvatarSelectionRequest: Identifiable {
    let id: Int
}

struct AvatarPicker: UIViewControllerRepresentable {
    let selection: Int
    let onDismiss: () -> Void
    let onImage: (UIImage) -> Void

    func makeUIViewController(context: Context) -> PHPickerViewController {
        var configuration = PHPickerConfiguration(photoLibrary: .shared())
        configuration.filter = .images
        configuration.selectionLimit = 1
        let picker = PHPickerViewController(configuration: configuration)
        picker.delegate = context.coordinator
        return picker
    }
    func updateUIViewController(_ controller: PHPickerViewController, context: Context) {
        context.coordinator.parent = self
    }
    func makeCoordinator() -> Coordinator { Coordinator(parent: self) }

    final class Coordinator: NSObject, PHPickerViewControllerDelegate {
        var parent: AvatarPicker
        private var request = 0
        init(parent: AvatarPicker) { self.parent = parent }
        func picker(_ picker: PHPickerViewController, didFinishPicking results: [PHPickerResult]) {
            load(results.first?.itemProvider)
        }
        func load(_ provider: NSItemProvider?) {
            request += 1
            let request = request
            let selection = parent.selection
            guard let provider else {
                Client.shared.cancelAvatarSelection(parent.selection)
                parent.onDismiss()
                return
            }
            guard let type = provider.registeredTypeIdentifiers.first(where: { UTType($0)?.conforms(to: .image) == true }) else {
                Client.shared.avatarImageFailed(selection: parent.selection)
                parent.onDismiss()
                return
            }
            // Decode while the provider's temporary URL is valid; ImageIO bounds the allocation.
            provider.loadFileRepresentation(forTypeIdentifier: type) { url, _ in
                let image = url.flatMap { try? AvatarImages.load($0) }
                Task { @MainActor in
                    guard request == self.request, selection == self.parent.selection,
                          Client.shared.isCurrentAvatarSelection(selection) else { return }
                    if let image { self.parent.onImage(image) }
                    else {
                        Client.shared.avatarImageFailed(selection: selection)
                        self.parent.onDismiss()
                    }
                }
            }
        }
    }
}

struct AvatarCrop: Equatable {
    var x: CGFloat = 0.5
    var y: CGFloat = 0.5
    var zoom: CGFloat = 1

    func rect(in size: CGSize) -> CGRect {
        let side = max(1, floor(min(size.width, size.height) / min(4, max(1, zoom))))
        return CGRect(x: floor(min(size.width - side, max(0, x * size.width - side / 2))),
                      y: floor(min(size.height - side, max(0, y * size.height - side / 2))), width: side, height: side)
    }
    mutating func move(dx: CGFloat, dy: CGFloat, in size: CGSize) {
        let side = rect(in: size).width
        x = min(1 - side / (2 * size.width), max(side / (2 * size.width), x + dx * side / size.width))
        y = min(1 - side / (2 * size.height), max(side / (2 * size.height), y + dy * side / size.height))
    }
}

enum AvatarImages {
    static func load(_ url: URL) throws -> UIImage {
        guard let source = CGImageSourceCreateWithURL(url as CFURL, [kCGImageSourceShouldCache: false] as CFDictionary),
              CGImageSourceGetCount(source) == 1,
              let thumbnail = CGImageSourceCreateThumbnailAtIndex(source, 0, [
                kCGImageSourceCreateThumbnailFromImageAlways: true,
                kCGImageSourceCreateThumbnailWithTransform: true,
                kCGImageSourceThumbnailMaxPixelSize: 2048,
                kCGImageSourceShouldCacheImmediately: true,
              ] as CFDictionary) else { throw NSError(domain: "AvatarImages", code: 1) }
        return UIImage(cgImage: thumbnail)
    }
    static func prepare(_ url: URL) throws -> (Data, [Data]) { try prepare(load(url), crop: AvatarCrop()) }
    static func prepare(_ image: UIImage, crop: AvatarCrop) throws -> (Data, [Data]) {
        guard image.imageOrientation == .up, let source = image.cgImage,
              let square = source.cropping(to: crop.rect(in: CGSize(width: source.width, height: source.height))) else {
            throw NSError(domain: "AvatarImages", code: 1)
        }
        let image = UIImage(cgImage: square)
        let preview = jpeg(image, maxSide: 640, quality: 0.9)
        let uploads = [(CGFloat(2048), CGFloat(0.9)), (768, 0.8), (256, 0.65)]
            .map { jpeg(image, maxSide: $0.0, quality: $0.1) }
        guard !preview.isEmpty, uploads.allSatisfy({ !$0.isEmpty && $0.count <= 8 * 1024 * 1024 }) else {
            throw NSError(domain: "AvatarImages", code: 2)
        }
        return (preview, uploads)
    }
    private static func jpeg(_ image: UIImage, maxSide: CGFloat, quality: CGFloat) -> Data {
        let side = max(1, floor(min(maxSide, image.size.width)))
        let size = CGSize(width: side, height: side)
        let format = UIGraphicsImageRendererFormat.default()
        format.scale = 1
        format.opaque = true
        return UIGraphicsImageRenderer(size: size, format: format).jpegData(withCompressionQuality: quality) { context in
            UIColor.white.setFill()
            context.fill(CGRect(origin: .zero, size: size))
            image.draw(in: CGRect(origin: .zero, size: size))
        }
    }
}

private struct AvatarSelectionPage: View {
    let selection: Int
    let onDismiss: () -> Void
    @State private var image: UIImage?
    var body: some View {
        if let image {
            AvatarCropPage(image: image, selection: selection, onDismiss: onDismiss)
                .id(ObjectIdentifier(image))
        } else {
            AvatarPicker(selection: selection, onDismiss: onDismiss, onImage: { image = $0 })
        }
    }
}

// UIScrollView supplies constrained native pan/pinch. Only its square viewport is exported.
struct AvatarCropCanvas: UIViewRepresentable {
    let image: UIImage
    @Binding var crop: AvatarCrop
    func makeCoordinator() -> Coordinator { Coordinator(parent: self) }
    func makeUIView(context: Context) -> CropScroll {
        let view = CropScroll()
        view.backgroundColor = .white // Match the existing opaque JPEG compositing for transparent sources.
        view.photo.image = image
        view.photo.frame = CGRect(origin: .zero, size: image.size)
        view.addSubview(view.photo)
        view.delegate = context.coordinator
        view.showsHorizontalScrollIndicator = false
        view.showsVerticalScrollIndicator = false
        view.bounces = false
        view.bouncesZoom = false
        view.contentInsetAdjustmentBehavior = .never
        view.onLayout = { [weak view, weak coordinator = context.coordinator] in
            if let view, let coordinator { coordinator.apply(to: view) }
        }
        return view
    }
    func updateUIView(_ view: CropScroll, context: Context) {
        context.coordinator.parent = self
        if context.coordinator.reported != crop { context.coordinator.apply(to: view) }
    }
    final class CropScroll: UIScrollView {
        let photo = UIImageView()
        var onLayout: (() -> Void)?
        private var previousSize = CGSize.zero
        override func layoutSubviews() {
            super.layoutSubviews()
            if bounds.size != previousSize { previousSize = bounds.size; onLayout?() }
        }
    }
    final class Coordinator: NSObject, UIScrollViewDelegate {
        var parent: AvatarCropCanvas
        var applying = false
        var reported: AvatarCrop?
        init(parent: AvatarCropCanvas) { self.parent = parent }
        func viewForZooming(in scrollView: UIScrollView) -> UIView? { (scrollView as? CropScroll)?.photo }
        func apply(to view: CropScroll) {
            guard view.bounds.width > 0, !applying else { return }
            applying = true
            reported = parent.crop
            defer { applying = false }
            let minimum = view.bounds.width / min(parent.image.size.width, parent.image.size.height)
            let rect = parent.crop.rect(in: parent.image.size)
            view.minimumZoomScale = minimum
            view.maximumZoomScale = minimum * 4
            view.setZoomScale(view.bounds.width / rect.width, animated: false)
            view.contentSize = CGSize(width: parent.image.size.width * view.zoomScale, height: parent.image.size.height * view.zoomScale)
            view.setContentOffset(CGPoint(x: rect.minX * view.zoomScale, y: rect.minY * view.zoomScale), animated: false)
        }
        func scrollViewDidScroll(_ scrollView: UIScrollView) { changed(scrollView) }
        func scrollViewDidZoom(_ scrollView: UIScrollView) { changed(scrollView) }
        func changed(_ view: UIScrollView) {
            guard !applying, view.bounds.width > 0, view.zoomScale > 0 else { return }
            let size = parent.image.size
            var value = AvatarCrop(x: (view.contentOffset.x + view.bounds.width / 2) / view.zoomScale / size.width,
                y: (view.contentOffset.y + view.bounds.height / 2) / view.zoomScale / size.height,
                zoom: view.zoomScale / (view.bounds.width / min(size.width, size.height)))
            value.move(dx: 0, dy: 0, in: size)
            reported = value
            if value != parent.crop { parent.crop = value }
        }
    }
}

struct AvatarCropPage: View {
    @Environment(\.appPalette) private var palette
    let image: UIImage
    let selection: Int
    let onDismiss: () -> Void
    @State private var crop = AvatarCrop()
    @State private var saving = false
    @State private var failed = false
    var body: some View {
        NavigationView {
            GeometryReader { geometry in
                let side = max(100, min(420, min(geometry.size.width - 32, geometry.size.height * 0.55)))
                ScrollView {
                    VStack(spacing: 20) {
                        Text(L10n.string("avatar_crop_hint")).font(.footnote).foregroundStyle(palette.muted)
                            .fixedSize(horizontal: false, vertical: true)
                        AvatarCropCanvas(image: image, crop: $crop)
                            .allowsHitTesting(!saving)
                            .frame(width: side, height: side).clipped()
                            .overlay(Rectangle().fill(.black.opacity(0.35)).mask(Rectangle().overlay(Circle().blendMode(.destinationOut)).compositingGroup()).allowsHitTesting(false))
                            .overlay(Rectangle().stroke(.white.opacity(0.8), lineWidth: 1).allowsHitTesting(false))
                            .overlay(Circle().stroke(.white, lineWidth: 2).allowsHitTesting(false))
                            .accessibilityElement(children: .ignore)
                            .accessibilityLabel(L10n.string("avatar_crop_area"))
                            .accessibilityHint(L10n.string("avatar_crop_hint"))
                            .accessibilityAction(named: Text(L10n.string("avatar_crop_left"))) { if !saving { crop.move(dx: -0.1, dy: 0, in: image.size) } }
                            .accessibilityAction(named: Text(L10n.string("avatar_crop_up"))) { if !saving { crop.move(dx: 0, dy: -0.1, in: image.size) } }
                            .accessibilityAction(named: Text(L10n.string("avatar_crop_down"))) { if !saving { crop.move(dx: 0, dy: 0.1, in: image.size) } }
                            .accessibilityAction(named: Text(L10n.string("avatar_crop_right"))) { if !saving { crop.move(dx: 0.1, dy: 0, in: image.size) } }
                        Text(L10n.string("avatar_crop_zoom")).frame(maxWidth: .infinity, alignment: .leading)
                        Slider(value: Binding(get: { crop.zoom }, set: { crop.zoom = $0; crop.move(dx: 0, dy: 0, in: image.size) }), in: 1...4).accessibilityLabel(L10n.string("avatar_crop_zoom"))
                        if failed { Text(L10n.string("avatar_crop_error")).foregroundStyle(palette.disconnect) }
                        Button {
                            guard !saving else { return }
                            saving = true
                            let value = crop
                            Task {
                                let result = await Task.detached(priority: .userInitiated) { try? AvatarImages.prepare(image, crop: value) }.value
                                if let result, await Client.shared.saveAvatar(preview: result.0, uploads: result.1, selection: selection) { onDismiss() }
                                else { failed = true; saving = false }
                            }
                        } label: {
                            HStack { if saving { ProgressView() }; Text(L10n.string(saving ? "avatar_crop_saving" : "avatar_crop_use")) }
                                .frame(maxWidth: .infinity, minHeight: 48)
                        }.appProminent(palette)
                    }.padding(16).frame(maxWidth: 580).frame(maxWidth: .infinity).disabled(saving)
                }.background(palette.background)
            }
            .navigationTitle(L10n.string("avatar_crop_title"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button(L10n.string("action_cancel"), action: onDismiss).disabled(saving) } }
        }.navigationViewStyle(.stack).interactiveDismissDisabled(saving)
    }
}
extension Color {
    init(hex: UInt32) { self.init(red: Double((hex >> 16) & 255) / 255, green: Double((hex >> 8) & 255) / 255, blue: Double(hex & 255) / 255) }
}
private struct ChannelMemberListHeightKey: PreferenceKey {
    static let defaultValue: CGFloat = 52
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = max(value, nextValue()) }
}
private struct ChannelMemberListPanObserver: UIViewRepresentable {
    @Binding var isPanning: Bool

    func makeUIView(context: Context) -> Observer { Observer() }
    func updateUIView(_ view: Observer, context: Context) {
        view.onPanning = { isPanning = $0 }
    }

    final class Observer: UIView {
        var onPanning: (Bool) -> Void = { _ in }
        private weak var pan: UIPanGestureRecognizer?

        override func didMoveToWindow() {
            super.didMoveToWindow()
            pan?.removeTarget(self, action: #selector(panChanged))
            pan = nil
            guard window != nil else { return }
            var ancestor = superview
            while let view = ancestor {
                if let scroll = view as? UIScrollView {
                    pan = scroll.panGestureRecognizer
                    pan?.addTarget(self, action: #selector(panChanged))
                    return
                }
                ancestor = view.superview
            }
        }

        @objc private func panChanged(_ gesture: UIPanGestureRecognizer) {
            switch gesture.state {
            case .began, .changed:
                onPanning(true)
            case .ended, .cancelled, .failed:
                // SwiftUI can invoke the row button during the same release that ends the scroll.
                DispatchQueue.main.async { [weak self] in
                    guard let self, let pan = self.pan, pan.state != .began, pan.state != .changed else { return }
                    self.onPanning(false)
                }
            default:
                break
            }
        }
    }
}

@MainActor private final class ChannelPrivateChatTransition {
    weak var source: UIView?
    weak var sheetAnchor: UIViewController?
    private var snapshot: UIView?

    private var presentedSheet: UIViewController? {
        guard let anchor = sheetAnchor, let window = source?.window, anchor.viewIfLoaded?.window === window else { return nil }
        var candidate = anchor.parent
        while let controller = candidate {
            if let presenter = controller.presentingViewController, presenter.presentedViewController === controller {
                guard !controller.isBeingPresented, !controller.isBeingDismissed,
                      controller.presentedViewController == nil else { return nil }
                return controller
            }
            candidate = controller.parent
        }
        return nil
    }

    func dismissSheet(onDismiss: @escaping () -> Void) -> Bool {
        guard snapshot != nil, let sheet = presentedSheet, let presenter = sheet.presentingViewController,
              let presentation = sheet.sheetPresentationController else { return false }
        // The snapshot already includes the scrim. Removing the live scrim also skips UIKit's fade-out.
        if #available(iOS 16.0, *) {
            presentation.largestUndimmedDetentIdentifier = presentation.detents.last?.identifier
        } else {
            presentation.largestUndimmedDetentIdentifier = .large
        }
        presenter.dismiss(animated: false, completion: onDismiss)
        return true
    }

    func capture() {
        guard snapshot == nil, let window = source?.window,
              let snapshot = window.snapshotView(afterScreenUpdates: false) else { return }
        snapshot.frame = window.bounds
        snapshot.isUserInteractionEnabled = false
        snapshot.accessibilityElementsHidden = true
        window.addSubview(snapshot)
        self.snapshot = snapshot
    }

    func moveToSource() {
        guard let snapshot, let source, let window = source.window else { clear(); return }
        // The native push now carries the frozen sheet and channel list away with Home.
        snapshot.frame = source.convert(window.bounds, from: window)
        source.addSubview(snapshot)
    }

    func clear() {
        snapshot?.removeFromSuperview()
        snapshot = nil
    }
}

private struct ChannelPrivateChatSource: UIViewRepresentable {
    let transition: ChannelPrivateChatTransition

    func makeCoordinator() -> ChannelPrivateChatTransition { transition }
    func makeUIView(context: Context) -> UIView {
        let view = UIView()
        view.isUserInteractionEnabled = false
        transition.source = view
        return view
    }
    func updateUIView(_ view: UIView, context: Context) {}
    static func dismantleUIView(_ view: UIView, coordinator: ChannelPrivateChatTransition) {
        if coordinator.source === view {
            coordinator.clear()
            coordinator.source = nil
        }
    }
}

private struct ChannelPrivateChatSheetAnchor: UIViewControllerRepresentable {
    let transition: ChannelPrivateChatTransition

    func makeUIViewController(context: Context) -> UIViewController {
        let controller = UIViewController()
        controller.view.isUserInteractionEnabled = false
        transition.sheetAnchor = controller
        return controller
    }
    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}

private struct ChannelPrivateChatArrival: UIViewControllerRepresentable {
    let transition: ChannelPrivateChatTransition

    func makeUIViewController(context: Context) -> Controller { Controller(transition: transition) }
    func updateUIViewController(_ controller: Controller, context: Context) {}

    final class Controller: UIViewController {
        let transition: ChannelPrivateChatTransition

        init(transition: ChannelPrivateChatTransition) {
            self.transition = transition
            super.init(nibName: nil, bundle: nil)
        }
        required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
        override func viewDidAppear(_ animated: Bool) {
            super.viewDidAppear(animated)
            transition.clear()
        }
    }
}

private struct PageTitle: View {
    static let inset: CGFloat = 14
    static let bottomSpacing: CGFloat = 8
    @EnvironmentObject private var language: LanguageSettings
    let key: String
    var body: some View {
        Text(L10n.string(key))
            .environment(\.locale, language.locale)
            .font(.system(.title3).weight(.heavy))
            .fixedSize(horizontal: false, vertical: true)
            .padding(.bottom, Self.bottomSpacing)
    }
}
private extension View {
    // Group each retained list so inactive descendants disappear together.
    // Setting accessibilityHidden(false) on an ancestor can re-expose decorations.
    @ViewBuilder func hidePaneFromAccessibility(_ hidden: Bool) -> some View {
        if #available(iOS 18, *) {
            accessibilityElement(children: .contain).accessibilityHidden(true, isEnabled: hidden)
        } else {
            accessibilityElement(children: .contain).accessibilityHidden(hidden)
        }
    }

    @ViewBuilder func hideChannelBackground(_ hidden: Bool) -> some View {
        if #available(iOS 18, *) { accessibilityHidden(true, isEnabled: hidden) }
        else { accessibilityHidden(hidden) }
    }

    func memberSurface(_ palette: AppPalette) -> some View {
        padding(.horizontal, palette.glass ? 12 : 0).padding(.vertical, palette.glass ? 5 : 0)
            .background(palette.glass ? palette.card : .clear, in: RoundedRectangle(cornerRadius: palette.cardRadius))
    }

    @ViewBuilder func appFormSize() -> some View {
        if #available(iOS 18.0, *) { presentationSizing(.form) }
        else { self }
    }

    @ViewBuilder func channelSheetBackground(_ paletteBackground: Color, height: CGFloat, docked: Bool) -> some View {
        if docked { self }
        else if #available(iOS 16.4, *) {
            // Keep the native glass appearance while filling the entire sheet.
            presentationBackground { paletteBackground }.presentationDetents([.height(height)])
        } else if #available(iOS 16.0, *) {
            background(paletteBackground.ignoresSafeArea()).presentationDetents([.height(height)])
        } else {
            background(paletteBackground.ignoresSafeArea())
        }
    }
}
@main struct MobileSpeakApp: App {
    @StateObject private var client = Client.shared
    @State private var windowLayout = WindowLayoutStore()
    @StateObject private var appearance = AppearanceSettings()
    @StateObject private var language = LanguageSettings()
    @Environment(\.scenePhase) private var phase
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    var body: some Scene {
        WindowGroup {
            NavigationView { HomeView(client: client, windowLayout: windowLayout) }
                .navigationViewStyle(.stack)
                .background(WindowLayoutProbe(store: windowLayout).allowsHitTesting(false))
                .environmentObject(windowLayout)
                .overlay(alignment: .top) { PokeBanner(client: client) }
                .onAppear { UNUserNotificationCenter.current().delegate = PokeNotifications.shared }
                .onChange(of: client.blocked) { _ in
                    client.pokeQueue.removeAll { client.isBlocked($0.uid) }
                }
                .onChange(of: client.state.serverConnectionTarget) { target in
                    client.pokeQueue.removeAll { $0.connection != target }
                    if target == nil { client.finishPoke(status: "unconfirmed") }
                    else { UNUserNotificationCenter.current().requestAuthorization(options: [.alert]) { _, _ in } }
                }
                .transaction { if reduceMotion { $0.disablesAnimations = true } }
                .environmentObject(language)
                .environment(\.locale, language.locale)
                .onChange(of: language.selection) { _ in client.refreshLocalizedNotices() }
                .onChange(of: language.systemLanguage) { _ in
                    if language.selection == .system { client.refreshLocalizedNotices() }
                }
                .modifier(AppAppearance(settings: appearance))
                .onAppear { client.setAppActive(phase == .active) }
                .onChange(of: phase) { phase in
                    client.setAppActive(phase == .active)
                    if phase == .active {
                        language.refreshSystemLanguage()
                        client.audioDidBecomeActive()
                    }
                }
                .onReceive(NotificationCenter.default.publisher(for: .AVAudioEngineConfigurationChange).receive(on: RunLoop.main)) { note in
                    if let source = note.object as? AVAudioEngine {
                        Task { await client.audioConfigurationChanged(source) }
                    }
                }
                .onReceive(NotificationCenter.default.publisher(for: AVAudioSession.interruptionNotification).receive(on: RunLoop.main)) { note in
                    guard let raw = note.userInfo?[AVAudioSessionInterruptionTypeKey] as? UInt,
                          let type = AVAudioSession.InterruptionType(rawValue: raw) else { return }
                    switch type {
                    case .began: client.audioInterruptionBegan()
                    case .ended:
                        let shouldResume = (note.userInfo?[AVAudioSessionInterruptionOptionKey] as? UInt)
                            .map { AVAudioSession.InterruptionOptions(rawValue: $0).contains(.shouldResume) } ?? true
                        client.audioInterruptionEnded(shouldResume: shouldResume)
                    @unknown default: break
                    }
                }
                .onReceive(NotificationCenter.default.publisher(for: AVAudioSession.routeChangeNotification).receive(on: RunLoop.main)) { note in
                    if let raw = note.userInfo?[AVAudioSessionRouteChangeReasonKey] as? UInt,
                       let reason = AVAudioSession.RouteChangeReason(rawValue: raw),
                       reason == .oldDeviceUnavailable || reason == .newDeviceAvailable {
                        client.audioRouteChanged()
                    }
                }
        }
    }
}
struct Avatar: View {
    @Environment(\.appPalette) private var palette
    let name: String
    var path: String? = nil
    var speaking = false
    var size: CGFloat = 34
    var member: Member? = nil
    private var markSize: CGFloat { size <= 24 ? 14 : size <= 30 ? 18 : 20 }
    var body: some View {
        ZStack {
            ZStack {
                palette.fill
                if member?.statusIcon == nil {
                    Text(String(name.prefix(2)).uppercased()).font(.system(size: size * 0.36, weight: .bold)).foregroundStyle(palette.onFill)
                }
                if let path { LocalImage(path: path).frame(width: size, height: size) }
            }
            .saturation(member?.away == true ? 0 : 1)
            .overlay { if member?.away == true { Color.black.opacity(0.75) } }
            .frame(width: size, height: size).clipShape(Circle())
            if let icon = member?.statusIcon {
                AppIcon(name: icon, size: markSize)
                    .foregroundStyle(icon == "afk" ? palette.badge : Color(hex: 0xF2F3F5))
                    .background {
                        if !palette.original && icon != "afk" && path != nil {
                            Circle().fill(.black.opacity(0.58)).padding(-2)
                        }
                    }
            }
        }
            .frame(width: size, height: size).clipShape(Circle())
            .overlay(Circle().strokeBorder(speaking ? palette.green : .clear, lineWidth: 3))
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(member?.accessibilityLabel ?? name)
    }
}
private struct BlockedAvatar: View {
    @Environment(\.appPalette) private var palette
    var size: CGFloat = 34

    var body: some View {
        Circle().fill(palette.blocked)
            .frame(width: size, height: size)
            .overlay(AppIcon(name: "member-block", size: size == 24 ? 16 : 22).foregroundStyle(palette.disconnect))
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(L10n.string("blocked_user"))
    }
}

// Keep the same presentation host while the window resizes or a child form is open.
private struct ChannelPresentation<Panel: View>: ViewModifier {
    @Binding var channel: Channel?
    let docked: Bool
    let sidebarWidth: CGFloat?
    let bottomInset: CGFloat
    let locked: Bool
    let onDismiss: () -> Void
    @ViewBuilder let panel: (Channel) -> Panel
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.appPalette) private var palette
    @GestureState private var drag: CGFloat = 0
    @Namespace private var dragSpace

    func body(content: Content) -> some View {
        let visible = docked && channel != nil
        let native = Binding<Channel?>(get: { docked ? nil : channel }, set: { if !docked { channel = $0 } })
        content
            .hideChannelBackground(visible && sidebarWidth == nil)
            .sheet(item: native, onDismiss: onDismiss, content: panel)
            .overlay {
                ZStack(alignment: .bottom) {
                    if docked, let channel {
                        Color.black.opacity(0.55).ignoresSafeArea(edges: sidebarWidth == nil ? .all : [.bottom, .trailing])
                            .onTapGesture { dismiss() }.accessibilityHidden(true)
                        panel(channel)
                            .foregroundColor(palette.text)
                            // Keep controls above the home indicator and leave the scrim visible below the card.
                            .padding(.bottom, max(0, bottomInset - 8))
                            .background(palette.background, in: RoundedRectangle(cornerRadius: 40, style: .continuous))
                            .contentShape(Rectangle())
                            .simultaneousGesture(pull)
                            .accessibilityAddTraits(sidebarWidth == nil ? .isModal : [])
                            .accessibilityAction(.escape) { dismiss() }
                            .padding(.horizontal, sidebarWidth == nil ? 0 : 8)
                            .padding(.bottom, 8)
                            .offset(y: drag)
                            .coordinateSpace(name: dragSpace)
                            .padding(.top, sidebarWidth == nil ? 0 : 52)
                            .transition(reduceMotion ? .opacity : .move(edge: .bottom))
                            .onDisappear(perform: onDismiss)
                    }
                }
                .padding(.leading, sidebarWidth.map { $0 + 1 } ?? 0)
                .ignoresSafeArea(.container, edges: .bottom)
                .animation(reduceMotion ? nil : .easeInOut(duration: 0.25), value: visible)
            }
    }

    private func dismiss() { if !locked { channel = nil } }
    private var pull: some Gesture {
        DragGesture(minimumDistance: 4, coordinateSpace: .named(dragSpace))
            .updating($drag) { value, offset, _ in
                if !locked && value.startLocation.y <= 72 { offset = max(0, value.translation.height) }
            }
            .onEnded { value in
                guard value.startLocation.y <= 72 else { return }
                if value.translation.height > 72 || value.predictedEndTranslation.height > 160 { dismiss() }
            }
    }
}

private struct PhoneLandscapeHeightKey: EnvironmentKey {
    static let defaultValue: CGFloat = 0
}

private extension EnvironmentValues {
    // Safe height before keyboard avoidance, zero outside landscape phones.
    var phoneLandscapeHeight: CGFloat {
        get { self[PhoneLandscapeHeightKey.self] }
        set { self[PhoneLandscapeHeightKey.self] = newValue }
    }
    var phoneLandscape: Bool { phoneLandscapeHeight > 0 }
}

struct ChannelCard: View {
    @Environment(\.phoneLandscape) private var landscape
    @Environment(\.appPalette) private var palette
    var blockedIDs: Set<UInt64> = []
    let channel: Channel
    let members: [Member]
    let selected: Bool
    let unread: Int
    var mentioned = false
    var embedded = false
    let onDetails: () -> Void
    let onChat: () -> Void

    var body: some View {
        let unreadLabel = unread > 0 ? L10n.format("chat_unread", unread) + (mentioned ? ", " + L10n.string("mentions") : "") : ""
        let chatIcon = AppIcon(name: "channel-chat", size: 28).frame(width: 48, height: 48)
            .background(palette.bottom).clipShape(RoundedRectangle(cornerRadius: 10))
            .foregroundStyle(selected ? palette.icon : palette.muted.opacity(0.45))
            .overlay(alignment: .topTrailing) {
                UnreadBadge(count: unread, mentioned: mentioned).offset(x: 5, y: -5).accessibilityHidden(true)
            }

        ZStack(alignment: .topTrailing) {
            Button(action: onDetails) {
                VStack(alignment: .leading, spacing: landscape ? 2 : 8) {
                    HStack(spacing: 11) {
                        ChannelIcon(channel: channel)
                        Text(channel.name).font(.system(size: 15, weight: .semibold)).lineLimit(1)
                            .foregroundStyle(selected && palette.glass ? palette.onSelected : palette.text)
                        Spacer(minLength: 0)
                    }.frame(minHeight: 48)
                        .padding(.trailing, embedded ? (unread > 0 ? 36 : 0) : (selected || unread > 0 ? 56 : 0))
                    if !members.isEmpty {
                        ChannelMemberPreview(members: members, summary: L10n.channelMembers(count: members.count),
                                             blockedIDs: blockedIDs).padding(.leading, 30)
                    }
                }.contentShape(Rectangle())
            }.buttonStyle(.plain)
                .accessibilityValue(selected && !embedded ? "" : unreadLabel)

            if embedded {
                UnreadBadge(count: unread, mentioned: mentioned).padding(.top, 12).accessibilityHidden(true)
            } else if selected {
                Button(action: onChat) { chatIcon }
                    .accessibilityLabel(L10n.format("channel_chat_open", channel.name))
                    .accessibilityValue(unreadLabel)
            } else if unread > 0 {
                chatIcon.allowsHitTesting(false).accessibilityHidden(true)
            }
        }.padding(.horizontal, 10).padding(.vertical, landscape ? 3 : 10).padding(.leading, 4)
            .background(selected ? palette.selected : palette.card)
            .clipShape(RoundedRectangle(cornerRadius: palette.cardRadius))
            .overlay(RoundedRectangle(cornerRadius: palette.cardRadius).stroke(selected ? palette.accent : palette.border, lineWidth: selected ? 2 : palette.glass ? 0 : 1))
    }
}

struct ChannelMemberPreview: View {
    @Environment(\.appPalette) private var palette
    let members: [Member]
    let summary: String
    var blockedIDs: Set<UInt64> = []

    @ViewBuilder private func avatar(_ member: Member) -> some View {
        if blockedIDs.contains(member.id) { BlockedAvatar(size: 24) }
        else { Avatar(name: member.name, path: member.avatarPath, speaking: member.speaking, size: 24, member: member) }
    }
    @Environment(\.legibilityWeight) private var legibilityWeight

    static func avatarCount(width: CGFloat, textWidth: CGFloat, memberCount: Int) -> Int {
        Int(min(CGFloat(max(0, memberCount)), floor(max(0, width - textWidth) / 29)))
    }

    static func nicknameWidth(width: CGFloat, textWidth: CGFloat, memberCount: Int,
                              nameWidth: CGFloat, minimumNameWidth: CGFloat) -> CGFloat {
        guard memberCount == 1, nameWidth > 0 else { return 0 }
        let available = width - textWidth - 34 // Avatar and two gaps; summary has priority.
        return available >= min(nameWidth, minimumNameWidth) ? min(nameWidth, available) : 0
    }

    var body: some View {
        if !members.isEmpty {
            let font = UIFont.systemFont(ofSize: 11, weight: legibilityWeight == .bold ? .semibold : .regular)
            let text = ChannelMemberPreviewText(text: summary, font: font, color: palette.muted)
            let textSize = text.size
            GeometryReader { proxy in
                Group {
                    if members.count == 1, let member = members.first {
                        let blocked = blockedIDs.contains(member.id)
                        let displayName = blocked ? L10n.string("blocked_user") : member.name
                        let name = ChannelMemberPreviewText(text: displayName, font: font, color: blocked ? palette.disconnect : palette.muted)
                        let minimum = ChannelMemberPreviewText(text: String(displayName.prefix(1)) + "…", font: font).size.width
                        let nameWidth = Self.nicknameWidth(width: proxy.size.width, textWidth: textSize.width,
                            memberCount: members.count, nameWidth: name.size.width, minimumNameWidth: minimum)
                        HStack(spacing: 5) {
                            if Self.avatarCount(width: proxy.size.width, textWidth: textSize.width, memberCount: 1) == 1 {
                                avatar(member)
                            }
                            if nameWidth > 0 { name.frame(width: nameWidth, height: name.size.height) }
                            text.frame(width: min(textSize.width, proxy.size.width), height: textSize.height)
                        }
                        .accessibilityElement(children: .ignore)
                        .accessibilityLabel((blocked ? displayName : member.accessibilityLabel) + ", " + summary)
                    } else {
                        HStack(spacing: 5) {
                            ForEach(Array(members.prefix(Self.avatarCount(width: proxy.size.width, textWidth: textSize.width, memberCount: members.count)))) { member in
                                avatar(member)
                            }
                            text.frame(width: min(textSize.width, proxy.size.width), height: textSize.height)
                        }
                    }
                }.frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
            }.frame(height: max(24, textSize.height))
        }
    }
}
private struct ChannelMemberPreviewText: UIViewRepresentable {
    let text: String
    let font: UIFont
    var color = Palette.muted

    var size: CGSize {
        let label = UILabel()
        configure(label)
        return label.intrinsicContentSize
    }

    func makeUIView(context: Context) -> UILabel {
        let label = UILabel()
        configure(label)
        return label
    }

    func updateUIView(_ label: UILabel, context: Context) { configure(label) }

    private func configure(_ label: UILabel) {
        label.text = text
        label.font = font
        label.textColor = UIColor(color)
        label.lineBreakMode = .byTruncatingTail
        // Let a text-only row stay within its width when the full summary cannot fit.
        label.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
    }
}
struct UnreadBadge: View {
    @Environment(\.appPalette) private var palette
    let count: Int
    var mentioned = false
    var body: some View {
        if count > 0 {
            Text((mentioned ? "@ " : "") + (count > 99 ? "99+" : String(count)))
                .font(.system(size: 10, weight: .bold))
                .foregroundStyle(.white)
                .padding(.horizontal, mentioned || count > 9 ? 5 : 0)
                .frame(minWidth: 18, minHeight: 18)
                .background(palette.badge, in: Capsule())
                .allowsHitTesting(false)
        }
    }
}
struct LocalImage: View {
    let path: String
    @State private var image: UIImage?
    var body: some View {
        Group {
            if let image { Image(uiImage: image).resizable().scaledToFill() }
            else { Color.clear }
        }.task(id: path) {
            image = nil
            let loaded = await Task.detached(priority: .utility) {
                let image = UIImage(contentsOfFile: path)
                if image == nil { try? FileManager.default.removeItem(atPath: path) }
                return image
            }.value
            guard !Task.isCancelled else { return }
            image = loaded
        }
    }
}
struct GroupIconImage: View {
    @Environment(\.appPalette) private var palette
    let icon: GroupIcon
    var body: some View {
        Group {
            if let path = icon.iconPath {
                LocalImage(path: path)
            } else if let label = icon.builtinLabel {
                ZStack(alignment: .bottomTrailing) {
                    AppIcon(name: "avatar-placeholder", size: 17).foregroundStyle(palette.muted)
                    Text(label).font(.system(size: 9, weight: .black))
                        .foregroundStyle(palette.disconnect).offset(x: 1, y: 1)
                }
            }
        }
        .frame(width: 18, height: 18)
        .clipShape(RoundedRectangle(cornerRadius: 3))
        .accessibilityLabel(icon.name)
    }
}
struct ChannelIcon: View {
    let channel: Channel
    var size: CGFloat = 21
    var body: some View {
        ZStack {
            AppIcon(name: channel.password ? "lock" : "channels", size: size)
            if let path = channel.iconPath { LocalImage(path: path) }
        }.frame(width: size, height: size).clipShape(RoundedRectangle(cornerRadius: 4))
    }
}
struct ChannelSheetState {
    enum AfterDismissal {
        case channel(Channel)
        case privateChat(Member, ServerConnectionTarget)
    }

    var selected: Channel?
    private var afterDismissal: AfterDismissal?
    private var privateSourceKey: String?
    private var descriptionRequested = false

    mutating func beginDescriptionRequest(for channel: Channel) -> Bool {
        guard selected?.conversation == channel.conversation, !descriptionRequested else { return false }
        descriptionRequested = true
        return true
    }
    // The binding can become nil before the dismissal animation finishes.
    private(set) var presentationID: UUID?
    var active: Bool { presentationID != nil }

    mutating func select(_ channel: Channel) {
        if case .privateChat = afterDismissal { return }
        if active { afterDismissal = .channel(channel) }
        else { presentationID = UUID(); selected = channel; descriptionRequested = false }
    }

    @discardableResult
    mutating func preparePrivateChat(_ member: Member, channelID: UInt64, snapshot: Snapshot) -> Bool {
        if case .privateChat = afterDismissal { return false }
        guard selected?.id == channelID, let connection = snapshot.serverConnectionTarget,
              let peer = snapshot.privateChatPeer(matching: member) else { return false }
        privateSourceKey = snapshot.channels.first { $0.id == channelID }?.conversation
        afterDismissal = .privateChat(peer, connection)
        return true
    }

    mutating func cancelAfterDismissal() { afterDismissal = nil }

    mutating func didDismiss(snapshot: Snapshot) -> AfterDismissal? {
        presentationID = nil
        selected = nil
        defer { afterDismissal = nil; privateSourceKey = nil }
        if case .privateChat(let member, let connection) = afterDismissal {
            if let privateSourceKey, !snapshot.channels.contains(where: { $0.conversation == privateSourceKey }) { return nil }
            guard snapshot.serverConnectionTarget == connection, let peer = snapshot.privateChatPeer(matching: member) else { return nil }
            return .privateChat(peer, connection)
        }
        return afterDismissal
    }
}
extension View {
    func avatarSelectionSheet(selection: Binding<AvatarSelectionRequest?>) -> some View {
        // The item supplies its ID at presentation time; a separate Boolean sheet
        // can capture the initial selection number on the very first opening.
        sheet(item: selection) { request in
            AvatarSelectionPage(selection: request.id, onDismiss: {
                guard selection.wrappedValue?.id == request.id else { return }
                Client.shared.cancelAvatarSelection(request.id)
                selection.wrappedValue = nil
            })
            .id(request.id)
            .onDisappear { Client.shared.cancelAvatarSelection(request.id) }
        }
    }
    func avatarClearConfirmation(isPresented: Binding<Bool>, connected: Bool, clear: @escaping () -> Void) -> some View {
        alert(L10n.string("avatar_remove"), isPresented: isPresented) {
            Button(L10n.string("action_cancel"), role: .cancel) {}
            Button(L10n.string("avatar_remove"), role: .destructive, action: clear)
        } message: {
            Text(L10n.string(connected ? "avatar_clear_confirm_connected" : "avatar_clear_confirm_offline"))
        }
    }
}

private struct VoiceAudioButtonStyle: ButtonStyle {
    @Environment(\.appPalette) private var palette
    let dragging: Bool
    let reduceMotion: Bool
    @Environment(\.isEnabled) private var enabled

    func makeBody(configuration: Configuration) -> some View {
        let pressed = enabled && configuration.isPressed && !dragging
        return configuration.label.opacity(enabled ? 1 : 0.5).background {
            ZStack {
                if pressed {
                    Circle()
                        .fill(palette.text.opacity(0.1))
                        .frame(width: 44, height: 44)
                        .transition(.asymmetric(insertion: .scale(scale: 0.4).combined(with: .opacity), removal: .opacity))
                }
            }
            .animation(reduceMotion || dragging || !enabled ? nil : .easeOut(duration: pressed ? 0.16 : 0.2), value: pressed)
            .allowsHitTesting(false)
            .accessibilityHidden(true)
        }
    }
}

// UIKit owns the pan and spring so a new press can stop at the presentation frame on iOS 15.
private struct VoiceDrawerHost: UIViewControllerRepresentable {
    let content: AnyView
    let glass: Bool
    let footerHeight: CGFloat
    let connected: Bool
    let expanded: Bool
    let travel: CGFloat
    let reduceMotion: Bool
    let onExpanded: (Bool) -> Void
    let onTouch: (Bool) -> Void

    func makeUIViewController(context: Context) -> VoiceDrawerController { VoiceDrawerController() }
    func updateUIViewController(_ controller: VoiceDrawerController, context: Context) {
        controller.configure(content: content, connected: connected, expanded: expanded, travel: travel,
                             glass: glass, footerHeight: footerHeight,
                             reduceMotion: reduceMotion, onExpanded: onExpanded, onTouch: onTouch)
    }
    static func dismantleUIViewController(_ controller: VoiceDrawerController, coordinator: ()) { controller.cancelMotion() }
}

private final class DrawerHitView: UIView {
    weak var pane: UIView?
    var currentFrame: (() -> CGRect)?
    var onPress: (() -> Void)?
    override func hitTest(_ point: CGPoint, with event: UIEvent?) -> UIView? {
        guard isUserInteractionEnabled, !isHidden, alpha > 0.01, bounds.contains(point),
              let pane else { return nil }
        let visible = currentFrame?() ?? pane.frame
        guard visible.contains(point) else { return nil }
        let radius = pane.layer.cornerRadius
        if radius > 0 {
            let corners: UIRectCorner = pane.layer.maskedCorners.contains(.layerMinXMaxYCorner) ? .allCorners : [.topLeft, .topRight]
            guard UIBezierPath(roundedRect: visible, byRoundingCorners: corners,
                               cornerRadii: CGSize(width: radius, height: radius)).contains(point) else { return nil }
        }
        if event?.allTouches?.contains(where: { $0.phase == .began }) == true { onPress?() }
        // The model frame already holds the spring's destination; route taps to the visible header.
        let frame = currentFrame?() ?? pane.frame
        return pane.hitTest(CGPoint(x: point.x - frame.minX, y: point.y - frame.minY), with: event) ?? self
    }
}

private final class DrawerPanRecognizer: UIPanGestureRecognizer {
    var onTapEnd: (() -> Void)?
    override func touchesMoved(_ touches: Set<UITouch>, with event: UIEvent) {
        super.touchesMoved(touches, with: event)
        if state == .failed { onTapEnd?() }
    }
    override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent) {
        super.touchesEnded(touches, with: event)
        if state == .failed { onTapEnd?() }
    }
    override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent) {
        super.touchesCancelled(touches, with: event)
        if state == .failed { onTapEnd?() }
    }
}

final class VoiceDrawerController: UIViewController, UIGestureRecognizerDelegate {
    static let headerHeight: CGFloat = 56
    private var footerHeight: CGFloat = 0
    private let host = UIHostingController(rootView: AnyView(EmptyView()))
    private let pane = UIView()
    private var glassBackdrop: UIVisualEffectView?
    private var animator: UIViewPropertyAnimator?
    private var springOrigin = CGRect.zero
    private var connected = false
    private var expanded = false
    private var automaticallyClosing = false
    private var travel: CGFloat = 0
    private var reduceMotion = false
    private var dragOrigin: CGFloat = 0
    private var dragTravel: CGFloat = 0
    private var gestureValid = false
    private var lastSize = CGSize.zero
    private var onExpanded: (Bool) -> Void = { _ in }
    private var onTouch: (Bool) -> Void = { _ in }
    private lazy var pan: DrawerPanRecognizer = {
        let recognizer = DrawerPanRecognizer(target: self, action: #selector(drag(_:)))
        recognizer.delegate = self
        recognizer.cancelsTouchesInView = true
        recognizer.onTapEnd = { [weak self] in
            guard let self, self.connected, !self.automaticallyClosing else { return }
            self.settle(velocity: 0)
        }
        return recognizer
    }()
    override func loadView() { view = DrawerHitView() }
    override func viewDidLoad() {
        super.viewDidLoad()
        view.clipsToBounds = true
        view.addSubview(pane)
        pane.backgroundColor = .clear
        pane.accessibilityIdentifier = "voice-drawer"
        pane.clipsToBounds = true
        addChild(host); pane.addSubview(host.view); host.didMove(toParent: self)
        host.view.autoresizingMask = []
        host.view.backgroundColor = .clear
        host.view.clipsToBounds = true
        let hitView = view as! DrawerHitView
        hitView.pane = pane
        hitView.currentFrame = { [weak self] in self?.presentationFrame ?? .zero }
        hitView.onPress = { [weak self] in
            guard let self, self.connected, !self.automaticallyClosing,
                  self.pan.state != .began, self.pan.state != .changed else { return }
            self.onTouch(false)
            self.stopSpring()
        }
        view.addGestureRecognizer(pan)
    }
    private func configureGlass(_ enabled: Bool) {
        guard #available(iOS 26, *), enabled != (glassBackdrop != nil) else { return }
        // A fast spring applies its initial velocity to position and bounds differently.
        // Pin the clipping pane to the glass bottom so only its height animates.
        let frame = pane.frame
        pane.layer.anchorPoint = CGPoint(x: 0.5, y: enabled ? 1 : 0.5)
        pane.frame = frame
        if enabled {
            // A fixed half-height radius turns the same capsule into a rounded panel as it grows.
            let radius = Self.headerHeight / 2
            let backdrop = UIVisualEffectView(effect: UIGlassEffect(style: .regular))
            backdrop.isUserInteractionEnabled = false
            backdrop.cornerConfiguration = .uniformCorners(radius: .fixed(radius))
            backdrop.frame = pane.frame
            view.insertSubview(backdrop, belowSubview: pane)
            glassBackdrop = backdrop
            pane.layer.cornerCurve = .continuous
            pane.layer.cornerRadius = radius
        } else {
            glassBackdrop?.removeFromSuperview()
            glassBackdrop = nil
            pane.layer.cornerCurve = .circular
            pane.layer.cornerRadius = 0
        }
        view.clipsToBounds = !enabled
    }
    func configure(content: AnyView, connected: Bool, expanded: Bool, travel: CGFloat, glass: Bool = false,
                   footerHeight: CGFloat = 0, reduceMotion: Bool,
                   onExpanded: @escaping (Bool) -> Void, onTouch: @escaping (Bool) -> Void) {
        loadViewIfNeeded()
        let connectionChanged = self.connected != connected
        let resized = self.travel != travel || glass != (glassBackdrop != nil) || self.footerHeight != footerHeight
        configureGlass(glass)
        if self.footerHeight != footerHeight {
            self.footerHeight = footerHeight
            pane.layer.maskedCorners = footerHeight > 0 ? [.layerMinXMinYCorner, .layerMaxXMinYCorner]
                : [.layerMinXMinYCorner, .layerMaxXMinYCorner, .layerMinXMaxYCorner, .layerMaxXMaxYCorner]
        }
        let changed = self.expanded != (connected && expanded)
        let continueClosing = automaticallyClosing && !(connected && expanded)
        let stopAnimation = reduceMotion && !self.reduceMotion
        self.connected = connected; self.expanded = connected && expanded
        self.travel = travel; self.reduceMotion = reduceMotion
        self.onExpanded = onExpanded; self.onTouch = onTouch
        host.rootView = content
        if connectionChanged || resized {
            cancelMotion()
            pan.isEnabled = connected && travel > 0
            if (connectionChanged && !connected) || continueClosing {
                automaticallyClosing = true
                self.expanded = false
                settle(velocity: 0)
            } else { render(self.expanded ? travel : 0) }
        } else if changed || stopAnimation {
            if changed { automaticallyClosing = false }
            settle(velocity: 0)
        }
    }
    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        guard lastSize != view.bounds.size else { return }
        lastSize = view.bounds.size
        let continueClosing = automaticallyClosing
        cancelMotion()
        pan.isEnabled = connected && travel > 0
        if continueClosing {
            automaticallyClosing = true
            settle(velocity: 0)
        } else { render(expanded && connected ? travel : 0) }
    }
    override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated)
        cancelMotion()
        pan.isEnabled = connected && travel > 0
        render(expanded && connected ? travel : 0)
    }
    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        cancelMotion()
        render(expanded && connected ? travel : 0)
    }
    func cancelMotion() {
        gestureValid = false
        automaticallyClosing = false
        pan.isEnabled = false
        stopSpring()
        releaseClickBlock()
    }
    private var presentationFrame: CGRect {
        animator == nil ? pane.frame : (pane.layer.presentation()?.frame ?? springOrigin)
    }
    private var offset: CGFloat {
        let frame = presentationFrame
        let collapsed = min(Self.headerHeight, view.bounds.height)
        // Keep the visible drawer height when an error banner or window change resizes the container.
        return frame.height > collapsed ? frame.height - collapsed : view.bounds.height - frame.minY - collapsed
    }
    private var resistanceLimit: CGFloat { min(16, max(0, view.bounds.height - Self.headerHeight - travel)) }
    private func releaseClickBlock() {
        DispatchQueue.main.async { [weak self] in
            guard let self, !self.gestureValid else { return }
            self.onTouch(false)
        }
    }
    private func render(_ offset: CGFloat) {
        let collapsed = min(Self.headerHeight, view.bounds.height)
        let height = min(view.bounds.height, collapsed + max(0, offset))
        // Keep SwiftUI's content laid out at its expanded size; only reveal it as the pane rises.
        host.view.frame = CGRect(x: 0, y: 0, width: view.bounds.width, height: min(view.bounds.height, collapsed + travel))
        let overshoot = glassBackdrop == nil ? min(0, offset) : 0
        pane.frame = CGRect(x: 0, y: view.bounds.height - height - overshoot, width: view.bounds.width, height: height)
        // Only the material extends behind the fixed PTT controls. The pan stays above them.
        glassBackdrop?.frame = CGRect(origin: pane.frame.origin,
                                      size: CGSize(width: pane.bounds.width, height: height + footerHeight))
    }
    private func stopSpring() {
        guard let animator else { return }
        let current = offset
        animator.stopAnimation(true)
        self.animator = nil
        render(current)
    }
    private func settle(velocity: CGFloat) {
        stopSpring()
        let target: CGFloat = connected && expanded ? travel : 0
        let distance = target - offset
        guard !reduceMotion, UIView.areAnimationsEnabled, abs(distance) > 0.5 else {
            automaticallyClosing = false
            render(target)
            return
        }
        // UIKit takes velocity relative to the remaining distance; pan velocity is downward pt/s.
        let relativeVelocity = min(8, max(-8, -velocity / distance))
        let timing = UISpringTimingParameters(dampingRatio: 1, initialVelocity: CGVector(dx: 0, dy: relativeVelocity))
        let animation = UIViewPropertyAnimator(duration: 0.45, timingParameters: timing)
        animation.addAnimations { [weak self] in self?.render(target) }
        animation.addCompletion { [weak self, weak animation] _ in
            guard let self, self.animator === animation else { return }
            self.animator = nil
            self.automaticallyClosing = false
            self.render(self.connected && self.expanded ? self.travel : 0)
        }
        springOrigin = pane.frame
        animator = animation
        animation.startAnimation()
    }
    func gestureRecognizerShouldBegin(_ gestureRecognizer: UIGestureRecognizer) -> Bool {
        let velocity = pan.velocity(in: view)
        var touched = host.view.hitTest(pan.location(in: host.view), with: nil)
        while let current = touched {
            if current is UIScrollView { return false }
            touched = current.superview
        }
        return connected && travel > 0 && abs(velocity.y) > abs(velocity.x)
    }
    @objc private func drag(_ recognizer: UIPanGestureRecognizer) {
        guard connected, travel > 0 else { return }
        switch recognizer.state {
        case .began:
            let closing = automaticallyClosing
            automaticallyClosing = false
            stopSpring()
            // Closing may retain a taller pane after a resize; resume dragging without jumping to the new anchor.
            dragTravel = closing || offset > travel + resistanceLimit ? max(travel, offset) : travel
            dragOrigin = HomeView.drawerRawOffset(offset, travel: dragTravel, limit: resistanceLimit)
            gestureValid = true; onTouch(true)
            fallthrough
        case .changed:
            guard gestureValid else { return }
            render(HomeView.drawerOffset(dragOrigin - recognizer.translation(in: view).y, travel: dragTravel, limit: resistanceLimit))
        case .ended:
            guard gestureValid else { return }
            gestureValid = false
            let velocity = recognizer.velocity(in: view).y
            expanded = HomeView.drawerShouldExpand(height: offset, travel: travel, velocity: velocity)
            onExpanded(expanded)
            settle(velocity: velocity)
            releaseClickBlock()
        case .cancelled, .failed:
            guard gestureValid else { return }
            gestureValid = false
            settle(velocity: 0)
            releaseClickBlock()
        default: break
        }
    }
}

enum DrawerToolPage { case home, volumes, files }

// Once a touch leaves or its context changes, only a new touch may acquire a token.
struct PushToTalkPress {
    private(set) var tracking = false
    private(set) var token: String?
    mutating func begin(token: String?) {
        guard !tracking else { return }
        tracking = true; self.token = token
    }
    mutating func cancel() -> String? {
        defer { token = nil }
        return token
    }
    mutating func release() -> String? {
        tracking = false
        return cancel()
    }
}

struct PushToTalkButton: View {
    @Environment(\.phoneLandscape) private var landscape
    @Environment(\.appPalette) private var palette
    @Environment(\.sizeCategory) private var sizeCategory
    let available: Bool
    let transmitting: Bool
    let token: String
    let begin: () -> String?
    let end: (String) -> Void
    var switching = false
    var interactive = true
    var iconOnly = false
    var body: some View {
        let loading = switching && palette.glass && !transmitting
        // Resolve both labels from the live locale, including when the icon is shown alone.
        let title = Text(LocalizedStringKey(loading ? "settings_audio_switching" : transmitting ? "voice_push_to_talk_active" : "voice_push_to_talk_hold"))
        let visibleTitle = !loading && !transmitting && sizeCategory.isAccessibilityCategory ? Text("voice_hold_compact") : title
        Button {} label: {
            HStack(spacing: 10) {
                if loading {
                    ProgressView().controlSize(.small).tint(palette.text).accessibilityHidden(true)
                } else {
                    AppIcon(name: palette.glass && transmitting ? "waveform" : "mic-on", size: 20).accessibilityHidden(true)
                }
                if !iconOnly {
                    visibleTitle
                        .fixedSize(horizontal: false, vertical: true).multilineTextAlignment(.center)
                }
            }
            .font(.headline).foregroundStyle(!available && palette.glass ? palette.text : .white)
            .frame(maxWidth: .infinity, minHeight: landscape ? 44 : 56)
        }
        // Match Join Channel's complete native style, including its added label insets.
        .appProminent(palette, tint: available ? (transmitting ? palette.transmitting : palette.fill) : palette.muted)
        .buttonBorderShape(.roundedRectangle(radius: palette.glass ? 35 : 14))
        .frame(maxWidth: .infinity)
        .fixedSize(horizontal: false, vertical: true)
        .disabled(!available)
        .background {
            if interactive { PushToTalkTouchObserver(available: available, token: token, begin: begin, end: end) }
        }
        .accessibilityIdentifier("push-to-talk")
        .accessibilityLabel(title)
        .accessibilityHint(Text("voice_push_to_talk_hint"))
    }
}

private struct PushToTalkTouchObserver: UIViewRepresentable {
    let available: Bool
    let token: String
    let begin: () -> String?
    let end: (String) -> Void
    func makeUIView(context: Context) -> PushToTalkTouchView { PushToTalkTouchView() }
    func updateUIView(_ view: PushToTalkTouchView, context: Context) {
        view.configure(available: available, token: token, begin: begin, end: end)
    }
    static func dismantleUIView(_ view: PushToTalkTouchView, coordinator: ()) { view.detach() }
}

// Observe the native button's touches without taking its hit test or changing its press feedback.
final class PushToTalkTouchView: UIView {
    fileprivate var available = false
    private var token = ""
    fileprivate var begin: () -> String? = { nil }
    fileprivate var end: (String) -> Void = { _ in }
    private weak var observedWindow: UIWindow?
    private(set) lazy var observer = PushToTalkTouchRecognizer(anchor: self)
    init() {
        super.init(frame: .zero)
        isUserInteractionEnabled = false
        accessibilityElementsHidden = true
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    func configure(available: Bool, token: String, begin: @escaping () -> String?, end: @escaping (String) -> Void) {
        if token != self.token || !available { observer.cancelPress(deferCallback: true) }
        self.available = available; self.token = token; self.begin = begin; self.end = end
    }
    override func didMoveToWindow() {
        super.didMoveToWindow()
        guard window !== observedWindow else { return }
        detach()
        if let window { observedWindow = window; window.addGestureRecognizer(observer) }
    }
    func detach() {
        observer.releasePress()
        observedWindow?.removeGestureRecognizer(observer)
        observedWindow = nil
    }
    fileprivate func accepts(_ touch: UITouch) -> Bool {
        guard let touched = touch.view else { return false }
        return acceptsHit(touched, location: touch.location(in: self))
    }
    func containsLocation(_ location: CGPoint) -> Bool {
        guard let window, bounds.contains(location) else { return false }
        var ancestor: UIView? = self
        while let view = ancestor, view !== window {
            guard !view.isHidden, view.alpha > 0.01,
                  !view.clipsToBounds || view.bounds.contains(convert(location, to: view)) else { return false }
            ancestor = view.superview
        }
        return true
    }
    func acceptsHit(_ touched: UIView, location: CGPoint) -> Bool {
        guard let window, touched.window === window, containsLocation(location) else { return false }
        // SwiftUI can insert a non-view responder between its hosting view and controller.
        var responder: UIResponder? = self
        while let current = responder {
            if let controller = current as? UIViewController {
                // Presented sheets and other hosting controllers must never activate the button underneath.
                return touched === controller.view || touched.isDescendant(of: controller.view)
            }
            responder = current.next
        }
        return false
    }
}

final class PushToTalkTouchRecognizer: UIGestureRecognizer, UIGestureRecognizerDelegate {
    private weak var anchor: PushToTalkTouchView?
    private weak var trackedTouch: UITouch?
    private(set) var press = PushToTalkPress()
    init(anchor: PushToTalkTouchView) {
        self.anchor = anchor
        super.init(target: nil, action: nil)
        name = "Push to talk raw touch observer"
        delegate = self
        cancelsTouchesInView = false
        delaysTouchesBegan = false
        delaysTouchesEnded = false
    }
    func gestureRecognizer(_ gestureRecognizer: UIGestureRecognizer, shouldReceive touch: UITouch) -> Bool {
        trackedTouch == nil && anchor?.accepts(touch) == true
    }
    func gestureRecognizer(_ gestureRecognizer: UIGestureRecognizer, shouldRecognizeSimultaneouslyWith otherGestureRecognizer: UIGestureRecognizer) -> Bool { true }
    override func canPrevent(_ preventedGestureRecognizer: UIGestureRecognizer) -> Bool { false }
    override func canBePrevented(by preventingGestureRecognizer: UIGestureRecognizer) -> Bool { false }
    override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent) {
        guard trackedTouch == nil, let touch = touches.first, let anchor, anchor.accepts(touch) else { return }
        trackedTouch = touch
        press.begin(token: anchor.available ? anchor.begin() : nil)
        state = .began
    }
    override func touchesMoved(_ touches: Set<UITouch>, with event: UIEvent) {
        guard let touch = trackedTouch, let anchor else { return }
        // SwiftUI may detach the original hit view while updating native press feedback.
        if !anchor.containsLocation(touch.location(in: anchor)) { cancelPress() }
        state = .changed
    }
    override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent) {
        guard let trackedTouch, touches.contains(trackedTouch) else { return }
        releasePress(); state = .ended
    }
    override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent) {
        guard let trackedTouch, touches.contains(trackedTouch) else { return }
        releasePress(); state = .cancelled
    }
    func cancelPress(deferCallback: Bool = false) {
        guard let token = press.cancel(), let end = anchor?.end else { return }
        // SwiftUI updates the bridge view during rendering; its callbacks may publish view state.
        if deferCallback { DispatchQueue.main.async { end(token) } } else { end(token) }
    }
    func releasePress() {
        trackedTouch = nil
        if let token = press.release() { anchor?.end(token) }
    }
    override func reset() { releasePress(); super.reset() }
}

private extension PushToTalkButton {
    @MainActor init(client: Client, active: Bool, interactive: Bool, iconOnly: Bool = false) {
        let switching = client.audioProcessingStatus == "switching"
        self.init(available: active && client.speech.available && !switching && !client.muted &&
                    !client.audioBusy && !client.needsMicrophonePermission,
                  transmitting: client.speech.transmitting, token: client.speech.token,
                  begin: client.beginPushToTalk, end: { client.endPushToTalk(token: $0) },
                  switching: switching, interactive: interactive, iconOnly: iconOnly)
    }
}

private enum TalkSlot { case sidebar, chat }
private struct TalkBounds: PreferenceKey {
    static let defaultValue: [TalkSlot: Anchor<CGRect>] = [:]
    static func reduce(value: inout [TalkSlot: Anchor<CGRect>], nextValue: () -> [TalkSlot: Anchor<CGRect>]) {
        value.merge(nextValue()) { _, new in new }
    }
}

private struct TalkProgress: EnvironmentKey {
    static let defaultValue: TalkProgress? = nil
    let fraction: CGFloat
    let locked: Bool
    var moving: Bool { fraction > 0 && fraction < 1 }
}

// Measure both destinations in the same coordinate space. The sidebar slides offscreen,
// so only its width and vertical position belong to the stationary leading edge.
private struct TalkTransition: AnimatableModifier {
    @Environment(\.appPalette) private var palette
    let client: Client
    let enabled: Bool
    let focused: Bool
    let sidebarOpening: Bool
    var animatableData: CGFloat

    func body(content: Content) -> some View {
        let t = animatableData
        // The sidebar hit-test guard outlasts its slide. Keep the resting tint while
        // the window-level recognizer is detached, including on the first frame.
        let phase = TalkProgress(fraction: t, locked: sidebarOpening || t != (focused ? 1 : 0))
        content.environment(\.talkProgress, enabled ? phase : nil)
            .overlayPreferenceValue(TalkBounds.self) { bounds in
                if enabled && phase.moving, let left = bounds[.sidebar], let right = bounds[.chat] {
                    GeometryReader { proxy in
                        let start = proxy[left], end = proxy[right]
                        let inset = PushToTalkBar.inset(inGlassDrawer: false)
                        let homeInset = PushToTalkBar.inset(inGlassDrawer: palette.glass)
                        let leading = homeInset + (inset - homeInset) * t
                        let width = start.width + (end.maxX - inset - start.width) * t
                        PushToTalkButton(client: client, active: true, interactive: false)
                            .frame(width: width)
                            .position(x: leading + width / 2, y: start.midY + (end.midY - start.midY) * t)
                    }
                    .transaction { $0.animation = nil }
                    .allowsHitTesting(false).accessibilityHidden(true)
                }
            }
    }
}

private extension EnvironmentValues {
    var talkProgress: TalkProgress? {
        get { self[TalkProgress.self] }
        set { self[TalkProgress.self] = newValue }
    }
}

struct PushToTalkBar: View {
    @Environment(\.phoneLandscape) private var landscape
    @Environment(\.appPalette) private var palette
    @Environment(\.sizeCategory) private var sizeCategory
    @Environment(\.talkProgress) private var progress
    @ObservedObject var client: Client
    var inGlassDrawer = false
    var active = true
    var sidebar = false

    static func inset(inGlassDrawer: Bool) -> CGFloat { inGlassDrawer ? 22 : 20 }

    @ViewBuilder private var permission: some View {
        let action = Button {
            Task { await client.requestPushToTalkPermission() }
        } label: {
            Text(LocalizedStringKey(client.microphonePermission == .denied ? "voice_microphone_settings" : "voice_microphone_allow"))
                .fixedSize(horizontal: false, vertical: true).multilineTextAlignment(.center)
        }
        .font(.footnote).frame(minHeight: 44).disabled(client.audioBusy)
        .accessibilityIdentifier("push-to-talk-permission")
        if inGlassDrawer {
            action.dynamicTypeSize(...DynamicTypeSize.accessibility1)
                .padding(.horizontal, 8)
        } else {
            // Outside the drawer the permission action needs its own glass surface.
            action.padding(.horizontal, palette.glass ? 16 : 0)
                .appGlass(palette, radius: 22)
        }
    }

    var body: some View {
        let moving = progress?.moving == true
        let locked = progress?.locked == true
        let opacity = progress.map { sidebar ? 1 - $0.fraction : $0.fraction } ?? 1
        if client.speech.mode == .pushToTalk && opacity > 0 {
            VStack(spacing: sizeCategory.isAccessibilityCategory ? 4 : 8) {
                let needsPermission = client.connected && !client.muted && client.needsMicrophonePermission
                if landscape && needsPermission {
                    // Keep the disabled mic and its permission action on one row.
                    HStack(spacing: 8) {
                        PushToTalkButton(client: client, active: false, interactive: false, iconOnly: true)
                            .frame(width: 64)
                        permission.frame(maxWidth: .infinity)
                    }
                } else {
                    PushToTalkButton(client: client, active: active, interactive: !locked)
                        .anchorPreference(key: TalkBounds.self, value: .bounds) { moving ? [sidebar ? .sidebar : .chat: $0] : [:] }
                        .opacity(moving ? 0 : 1)
                        .animation(nil, value: moving)
                    if needsPermission { permission }
                }
            }
            .padding(.horizontal, Self.inset(inGlassDrawer: inGlassDrawer))
            .padding(.top, inGlassDrawer ? 0 : landscape ? 4 : 12)
            .padding(.bottom, landscape ? 4 : inGlassDrawer ? 10 : 8)
            .fixedSize(horizontal: false, vertical: true)
            .background(palette.glass ? .clear : palette.bottom)
            .opacity(opacity)
            .allowsHitTesting(!locked).accessibilityHidden(moving)
        }
    }
}

// A local system navigation stack keeps the drawer's fixed chrome and vertical pan outside the push.
private struct DrawerNavigationHost: UIViewControllerRepresentable {
    let page: DrawerToolPage
    let home: AnyView
    let detail: AnyView
    let reduceMotion: Bool

    func makeUIViewController(context: Context) -> DrawerNavigationController { DrawerNavigationController() }
    func updateUIViewController(_ controller: DrawerNavigationController, context: Context) {
        controller.configure(page: page, home: home, detail: detail, reduceMotion: reduceMotion)
    }
}

final class DrawerNavigationController: UINavigationController, UINavigationControllerDelegate {
    private let home = UIHostingController(rootView: AnyView(EmptyView()))
    private var detail: UIHostingController<AnyView>?
    private var requestedPage = DrawerToolPage.home
    private var detailContent = AnyView(EmptyView())
    private var reduceMotion = false
    private(set) var page = DrawerToolPage.home
    private(set) var switching = false

    init() { super.init(nibName: nil, bundle: nil) }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    override func viewDidLoad() {
        super.viewDidLoad()
        delegate = self
        setNavigationBarHidden(true, animated: false)
        interactivePopGestureRecognizer?.isEnabled = false
        if #available(iOS 26.0, *) { interactiveContentPopGestureRecognizer?.isEnabled = false }
        view.backgroundColor = .clear
        view.clipsToBounds = true
        home.view.backgroundColor = .clear
        setViewControllers([home], animated: false)
    }

    func configure(page: DrawerToolPage, home: AnyView, detail: AnyView, reduceMotion: Bool) {
        loadViewIfNeeded()
        requestedPage = page
        detailContent = detail
        self.reduceMotion = reduceMotion
        self.home.rootView = home
        // Do not feed a closed/cleared core snapshot into the outgoing file page.
        if page != .home && page == self.page { self.detail?.rootView = detail }
        synchronize()
    }

    private func synchronize() {
        guard !switching, requestedPage != page else { return }
        let animated = view.window != nil && !reduceMotion && !UIAccessibility.isReduceMotionEnabled && UIView.areAnimationsEnabled
        if page != .home {
            page = .home
            switching = animated
            setViewControllers([home], animated: animated)
        } else {
            page = requestedPage
            let controller = UIHostingController(rootView: detailContent)
            controller.view.backgroundColor = .clear
            if animated {
                // Measure the first visible rows before UIKit begins the push.
                // A cold SwiftUI file list can otherwise stall the first frames.
                controller.view.frame = view.bounds
                controller.view.layoutIfNeeded()
            }
            detail = controller
            switching = animated
            setViewControllers([home, controller], animated: animated)
        }
        if !animated { synchronize() }
    }

    func navigationController(_ navigationController: UINavigationController, willShow viewController: UIViewController, animated: Bool) {
        for controller in [home, detail].compactMap({ $0 }) {
            controller.view.isUserInteractionEnabled = !animated && controller === viewController
            controller.view.accessibilityElementsHidden = animated || controller !== viewController
        }
    }

    func navigationController(_ navigationController: UINavigationController, didShow viewController: UIViewController, animated: Bool) {
        switching = false
        for controller in [home, detail].compactMap({ $0 }) {
            controller.view.isUserInteractionEnabled = controller === viewController
            controller.view.accessibilityElementsHidden = controller !== viewController
        }
        if viewController === home { detail = nil }
        synchronize()
    }
}

// A change in the banner moves the classic scroll frame or changes the glass
// top inset. Preserve the same content coordinate in either layout.
private final class HomeBannerOffsets {
    let lists = NSHashTable<HomeListProbe.View>.weakObjects()
    var height: CGFloat = 0

    func beginResize() {
        for list in lists.allObjects {
            list.anchor = nil
            guard let scroll = list.idleScroll else { continue }
            let offset = scroll.contentOffset.y + scroll.adjustedContentInset.top
            if offset > 0.5 { list.anchor = offset - height }
        }
    }

    func resize(to next: CGFloat) {
        height = next
        for list in lists.allObjects {
            guard let anchor = list.anchor else { continue }
            guard let scroll = list.idleScroll else { list.anchor = nil; continue }
            // The scroll bounds can still reflect the previous animation frame.
            // Leave bottom clamping to the list once its new bounds are committed.
            let y = max(0, anchor + next) - scroll.adjustedContentInset.top
            if abs(scroll.contentOffset.y - y) > 0.1 {
                scroll.setContentOffset(CGPoint(x: scroll.contentOffset.x, y: y), animated: false)
            }
        }
    }
}

private struct HomeListProbe: UIViewRepresentable {
    let offsets: HomeBannerOffsets

    final class View: UIView {
        var anchor: CGFloat?
        var idleScroll: UIScrollView? {
            guard window != nil else { return nil }
            var ancestor = superview
            while let view = ancestor, !(view is UIScrollView) { ancestor = view.superview }
            guard let scroll = ancestor as? UIScrollView, !scroll.isTracking,
                  !scroll.isDragging, !scroll.isDecelerating else { return nil }
            return scroll
        }
    }

    func makeUIView(context: Context) -> View {
        let view = View()
        offsets.lists.add(view)
        return view
    }
    func updateUIView(_ view: View, context: Context) {}
}

// Animate only the banner layout. Lists at the top follow the changing height.
private struct BannerHeight: AnimatableModifier {
    var animatableData: CGFloat

    func body(content: Content) -> some View {
        content.frame(height: animatableData < 0 ? nil : animatableData, alignment: .top).clipped()
    }
}

private struct HomeErrorBanner: View {
    @Environment(\.phoneLandscape) private var landscape
    @Environment(\.appPalette) private var palette
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    let message: String?
    let onClose: () -> Void
    @State private var height: CGFloat?

    private let offsets: HomeBannerOffsets?

    init(message: String?, offsets: HomeBannerOffsets? = nil, onClose: @escaping () -> Void) {
        self.offsets = offsets
        self.message = message
        self.onClose = onClose
        // An error already present at mount uses its intrinsic height immediately.
        _height = State(initialValue: message == nil ? 0 : nil)
    }

    private var animation: Animation? { reduceMotion ? nil : .easeOut(duration: 0.25) }

    var body: some View {
        ZStack(alignment: .top) {
            // Keep a full-width host for the outgoing view during its fade.
            Color.clear.frame(height: 0)
            if let message {
                bannerContent(message)
                    .animation(animation, value: message)
                    .transition(.opacity)
            }
        }
        .animation(animation, value: message != nil)
        .fixedSize(horizontal: false, vertical: true)
        .background(GeometryReader { proxy in
            Color.clear
                .onAppear { height = proxy.size.height }
                .onChange(of: proxy.size.height) { measured in
                    offsets?.beginResize()
                    withAnimation(animation) { height = measured }
                }
        })
        .modifier(BannerHeight(animatableData: height ?? -1))
        .background(GeometryReader { proxy in
            Color.clear
                .onAppear { offsets?.height = proxy.size.height }
                .onChange(of: proxy.size.height) { offsets?.resize(to: $0) }
        })
        .allowsHitTesting(message != nil)
        .accessibilityHidden(message == nil)
    }

    @ViewBuilder private func bannerContent(_ error: String) -> some View {
        let banner = HStack(spacing: 8) {
            if palette.glass {
                Image(systemName: "exclamationmark.circle.fill")
                    .foregroundStyle(palette.disconnect).accessibilityHidden(true)
            }
            ZStack(alignment: .leading) {
                let text = Text(error).font(.footnote)
                if landscape {
                    // Reserve a row for the message and keep the dismiss button stationary.
                    ScrollView {
                        text.fixedSize(horizontal: false, vertical: true)
                            .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
                    }.frame(height: 44).id(error).transition(.opacity)
                } else {
                    text.id(error).transition(.opacity)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.vertical, palette.glass && !landscape ? 10 : 0)
            Button(action: onClose) {
                Image(systemName: "xmark").frame(width: 44, height: 44).contentShape(Rectangle())
            }.accessibilityLabel(L10n.string("accessibility_close_error"))
        }.padding(.leading, 16)
        if palette.glass {
            banner.appGlass(palette, radius: 22)
                .padding(.horizontal, 12).padding(.top, 2).padding(.bottom, 6)
        } else {
            banner.background(palette.errorBackground)
        }
    }
}

// Session identity is independent of size, locale and palette.
struct NavigationSession: Equatable {
    let status: String
    let connectionID: String?
    let server: ServerConnectionTarget?
    init(_ snapshot: Snapshot) {
        status = snapshot.status
        connectionID = snapshot.connectionId
        server = snapshot.serverConnectionTarget
    }

    func retrying(_ target: ServerConnectionTarget?) -> Bool {
        status == "reconnecting" && connectionID != nil && target?.connectionId == connectionID
    }
}

struct HomeNavigation {
    enum Settings: String, Hashable { case appearance, language, blocked, about }
    // A default detail in a wide window is not a request to push a phone page.
    var settings: Settings = .appearance
    var settingsSelected = false
    var aboutPath: [SettingsStep] = []

    mutating func selectSettings(_ page: Settings) {
        settingsSelected = true
        if settings != page { settings = page }
    }
    var tab = 0
    var channelSheet = ChannelSheetState()
    var channelChat: Channel?
    var privateChatMember: Member?
    var privateSource = 1
    var privateSelected = false

    mutating func browse() {
        channelChat = nil
        privateSelected = false
    }

    var serverEventsTarget: ServerConnectionTarget?
    // Browsing files is a presentation choice. The directory and transfers
    // themselves stay in the existing connection-scoped file service.
    var filesChannel: String?

    mutating func leaveTools() {
        userVolumesOpen = false
        serverEventsTarget = nil
        filesChannel = nil
    }

    var drawerExpanded = false
    var userVolumesOpen = false
    var connection: ServerConnectionTarget?

    // Only actions and native back bindings select a page. An incoming
    // snapshot can invalidate a target but never pushes a destination.
    mutating func reconcile(_ snapshot: Snapshot) -> Bool {
        let session = NavigationSession(snapshot)
        if session.retrying(connection) { return false }
        let changed = connection != session.server || session.server == nil
        connection = session.server
        if changed {
            channelChat = nil
            privateChatMember = nil
            privateSelected = false
            filesChannel = nil
            // A kick can end voice while leaving this connection's event log readable.
            if serverEventsTarget?.connectionId != snapshot.connectionId { serverEventsTarget = nil }
            drawerExpanded = false
            userVolumesOpen = false
        } else if channelChat?.conversation != snapshot.currentChannelConversation {
            channelChat = nil
        }
        return changed
    }
}

// Recompute the remaining chat width on every frame, including a reversal mid-slide.
private struct SidebarReveal: AnimatableModifier {
    let width: CGFloat?
    let tablet: Bool
    var fraction: CGFloat
    var animatableData: CGFloat {
        get { fraction }
        set { fraction = newValue }
    }

    func body(content: Content) -> some View {
        if tablet {
            content.frame(width: width.map { $0 * fraction }, alignment: .trailing)
        } else {
            content.offset(x: (fraction - 1) * (width ?? 0))
                .frame(width: width.map { $0 * fraction }, alignment: .leading)
                .opacity(fraction)
        }
    }
}

struct HomeView: View {
    @Environment(\.appPalette) private var palette
    @ObservedObject var client: Client
    @ObservedObject private var windowLayout: WindowLayoutStore
    @AppStorage("mobilespeak.channelSidebarHidden") private var sidebarHidden = false
    @State private var readings = ConversationReadings()
    @State private var settingsScroll = PaneScrollPositions()
    @State private var eventPositions = PaneScrollPositions()
    @State private var volumePositions = PaneScrollPositions()
    @StateObject private var fileBrowser = ChannelFileBrowser()
    @State private var sidebarOpening = false
    @State private var disconnectAfter: TimeInterval = 0
    @State private var navigation: HomeNavigation

    init(client: Client, tab: Int = 0, windowLayout: WindowLayoutStore = WindowLayoutStore()) {
        self.windowLayout = windowLayout
        self.client = client
        _navigation = State(initialValue: HomeNavigation(tab: tab, connection: client.state.serverConnectionTarget))
    }

    @EnvironmentObject private var language: LanguageSettings
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.sizeCategory) private var sizeCategory
    @State private var networkPanelHeight: CGFloat = 0
    @State private var toolCardsHeight: CGFloat = 0
    @State private var drawerBlocksClick = false
    @State private var drawerWasSplit = false
    @State private var showConnect = false
    @State private var editingBookmark: Bookmark?
    @State private var deletingBookmark: Bookmark?
    @State private var nicknamePresented = false
    @State private var avatarClearPresented = false
    @State private var avatarSelection: AvatarSelectionRequest?
    @State private var channelReport: MemberTarget?
    @State private var memberReport: MemberTarget?
    @StateObject private var paneMotion = ChatPaneMotion()
    @State private var channelPrivateChatTransition = ChannelPrivateChatTransition()
    @State private var editingChannel: ChannelEditSelection?
    @State private var rootChannelCreation: ChannelCreation?
    @State private var childChannelCreation: ChannelCreation?
    @State private var movingChannel: ChannelEditSelection?
    @State private var deletingChannel: ChannelEditSelection?
    @State private var channelDeleteRequest: String?
    @State private var channelDeleteError: String?
    @State private var channelToReveal: UInt64?
    @State private var lockedChannel: Channel?
    @State private var channelPassword = ""
    @State private var channelMemberListPanning = false
    @State private var channelMemberListHeight: CGFloat = 52
    @State private var viewportHeight: CGFloat = 0
    @State private var bannerOffsets = HomeBannerOffsets()
    private func createRootChannel(_ target: ServerConnectionTarget) {
        guard !focused, target == client.state.serverConnectionTarget else { return }
        if split { navigation.browse() }
        rootChannelCreation = ChannelCreation(target: target, parent: nil)
    }

    @ViewBuilder private var homeHeader: some View {
        HStack(spacing: 11) {
            if let server = client.state.server, let target = client.state.serverConnectionTarget {
                Button {
                    guard !focused, target == client.state.serverConnectionTarget else { return }
                    navigation.drawerExpanded = false
                    navigation.leaveTools()
                    navigation.serverEventsTarget = target
                } label: {
                    HStack(spacing: 11) {
                        AppIcon(name: "server-events", size: 28).foregroundStyle(palette.icon)
                            .frame(width: 34, height: 34)
                            .accessibilityHidden(true)
                        Text(server).font(.system(size: 16, weight: .heavy)).lineLimit(1)
                    }
                    .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(L10n.format("server_events_open", server))
                .accessibilityHidden(focused)
            } else {
                if let server = client.state.server {
                    Avatar(name: server).accessibilityHidden(true)
                } else {
                    Image("AppLogo").resizable().frame(width: 34, height: 34).clipShape(RoundedRectangle(cornerRadius: 8)).accessibilityLabel("MobileSpeak")
                }
                Text(client.state.server ?? "MobileSpeak").font(.system(size: 16, weight: .heavy)).lineLimit(1)
                Spacer(minLength: 0)
            }
            if landscape, navigation.tab == 0, let target = client.state.serverConnectionTarget {
                Button { createRootChannel(target) } label: {
                    AppIcon(name: "plus", size: 22).frame(width: 48, height: 48).contentShape(Rectangle())
                }
                .foregroundStyle(palette.accent)
                .accessibilityLabel(L10n.string("channel_create_title"))
            }
            if client.connected || client.busy {
                Button {
                    guard !focused, ProcessInfo.processInfo.systemUptime >= disconnectAfter else { return }
                    client.disconnect()
                } label: {
                    Image("Icon-off").renderingMode(.original).resizable().scaledToFit()
                        .frame(width: 34, height: 34)
                        .frame(width: 44, height: 44)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(L10n.string("action_disconnect"))
                .accessibilityHidden(focused)
            }
        }.padding(.horizontal, 14)
            .padding(.leading, windowLayout.windowed ? 52 : 0)
            .frame(height: headerHeight)
            .appGlass(palette).padding(.horizontal, palette.glass ? 12 : 0)
            .padding(.vertical, palette.glass ? (landscape ? 2 : 6) : 0)
        if !palette.glass { Divider() }
        if !landscape && !tablet { homeBanner }
    }

    @ViewBuilder private var homeBanner: some View {
        if !focused { HomeErrorBanner(message: client.error, offsets: bannerOffsets) { client.error = nil } }
    }

    // The raw touch recognizer lives on UIWindow and does not inherit
    // SwiftUI hit testing while the sidebar slides into place.
    private var homePTTActive: Bool {
        (animatesTalk || (!sidebarOpening && !focused)) && !blocksSidebar && !compactSettings && !settingsModal &&
            (split || showingFiles || showingVolumes || (navigation.serverEventsTarget == nil &&
                !navigation.privateSelected && navigation.channelChat == nil))
    }

    // A short phone may fall back to one pane. Share the available width
    // with the tabs so the voice controls still leave a scrollable list.
    private var inlineTalk: Bool {
        landscape && !split && client.speech.mode == .pushToTalk && (windowLayout.current?.content.width ?? 0) >= 560
    }

    @ViewBuilder private var homeFooter: some View {
        if inlineTalk {
            HStack(spacing: 0) {
                PushToTalkBar(client: client, active: homePTTActive, sidebar: true)
                homeTabs.frame(maxWidth: .infinity)
            }.background(palette.glass ? .clear : palette.bottom)
        } else {
            if !palette.glass && (!focused || animatesTalk) {
                PushToTalkBar(client: client, active: homePTTActive, sidebar: true).transition(.identity)
            }
            homeTabs
        }
    }

    @ViewBuilder private var homeTabs: some View {
        if #available(iOS 26, *), palette.glass {
            GlassTabs(selection: Binding(get: { navigation.tab }, set: selectTab), locale: language.locale,
                      channels: client.channelUnreadTotal, members: client.privateUnreadTotal, sidebar: split || inlineTalk)
                .frame(height: GlassTabs.height).padding(.top, landscape ? 12 : 18)
        } else {
            // On short screens the PTT permission prompt can wrap and squeeze the drawer below 44 pt.
            let compactPTT = viewportHeight < 600 && sizeCategory.isAccessibilityCategory && client.speech.mode == .pushToTalk
            HStack {
                navigation(L10n.string("tab_channels"), "channels", 0)
                navigation(L10n.string("tab_members"), "members", 1)
                navigation(L10n.string("tab_settings"), "settings", 2)
            }
            // Classic labels end about 3.3 pt above the button edge. Match the glass label gap (~30.7 pt).
            .padding(.top, landscape ? 4 : compactPTT ? 0 : 10).padding(.bottom, landscape ? 4 : 27.33).background(palette.bottom)
        }
    }

    private var homePages: some View {
        ZStack {
            Group {
                if welcomePane { bookmarkList.disabled(client.busy) }
                else if client.busy { VStack(spacing: 20) { ProgressView(); Text(L10n.string(client.reconnecting ? "status_reconnecting" : "status_connecting_server")) }.frame(maxWidth: .infinity, maxHeight: .infinity) }
                else if !client.connected { if client.bookmarks.isEmpty { empty } else { bookmarkList } }
                else {
                    ZStack {
                        channels
                            .opacity(navigation.tab == 0 ? 1 : 0)
                            .allowsHitTesting(navigation.tab == 0)
                            .hidePaneFromAccessibility(navigation.tab != 0)
                        members
                            .opacity(navigation.tab == 1 ? 1 : 0)
                            .allowsHitTesting(navigation.tab == 1)
                            .hidePaneFromAccessibility(navigation.tab != 1)
                    }
                }
            }
            .opacity(navigation.tab == 2 ? 0 : 1)
            .allowsHitTesting(navigation.tab != 2)
            .hidePaneFromAccessibility(navigation.tab == 2)
            settings
                .opacity(navigation.tab == 2 ? 1 : 0)
                .allowsHitTesting(navigation.tab == 2)
                .hidePaneFromAccessibility(navigation.tab != 2)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    private func homeLayout(bottomInset: CGFloat) -> some View {
        VStack(spacing: 0) {
            if !palette.glass { homeHeader }
            GeometryReader { space in
                GeometryReader { viewport in
                    ZStack(alignment: .bottom) {
                        // Lists draw under the glass and can scroll clear of both the header and PTT.
                        homePages
                            .safeAreaInset(edge: .top, spacing: 0) {
                                if landscape || tablet {
                                    homeBanner.padding(.top, landscape && client.error != nil ? (palette.glass ? 4 : 8) : 0)
                                }
                            }
                            .padding(.bottom, palette.glass ? 0 : VoiceDrawerController.headerHeight)
                            .safeAreaInset(edge: .bottom, spacing: 0) {
                                if palette.glass {
                                    Color.clear.frame(height: VoiceDrawerController.headerHeight).allowsHitTesting(false)
                                }
                            }
                            .overlay(alignment: .bottom) {
                                if landscape && palette.glass, let layout = windowLayout.current {
                                    // Fade scrolling avatars behind the glass voice controls and tabs.
                                    let below = max(0, layout.size.height - viewport.frame(in: .global).maxY)
                                    let height = VoiceDrawerController.headerHeight + below
                                    LinearGradient(stops: [
                                        .init(color: palette.background.opacity(0), location: 0),
                                        .init(color: palette.background.opacity(0.9), location: 18 / height),
                                        .init(color: palette.background, location: 1)
                                    ], startPoint: .top, endPoint: .bottom)
                                    .frame(height: height).offset(y: below)
                                    .allowsHitTesting(false).accessibilityHidden(true)
                                }
                            }
                        // Glass already includes vertical padding below its server pill.
                        let gap: CGFloat = landscape || tablet ? (palette.glass ? (landscape ? 6 : 2) : 8) : 0
                        voiceDrawer(availableHeight: max(0, viewport.size.height - gap),
                                    footerHeight: palette.glass ? max(0, space.size.height - viewport.size.height) : 0)
                            .padding(.top, gap)
                    }.frame(maxWidth: .infinity, maxHeight: .infinity).contentShape(Rectangle())
                }
                .safeAreaInset(edge: .bottom, spacing: 0) {
                    if palette.glass && !inlineTalk && (!focused || animatesTalk) {
                        PushToTalkBar(client: client, inGlassDrawer: true, active: homePTTActive, sidebar: true)
                            .transition(.identity)
                    }
                }
            }
            .safeAreaInset(edge: .top, spacing: 0) {
                if palette.glass { VStack(spacing: 0) { homeHeader } }
            }
            .safeAreaInset(edge: .bottom, spacing: 0) {
                if palette.glass {
                    // The 64 pt UITabBar already leaves about 11 pt below the visible capsule.
                    let capsuleGap: CGFloat = 18
                    let nativeGap: CGFloat = 11
                    VStack(spacing: 0) { homeFooter }
                        .padding(.bottom, landscape ? -min(bottomInset, 10) : capsuleGap - nativeGap - min(bottomInset, 34))
                }
            }
            if !palette.glass { homeFooter }
        }
        // Measure the classic tab row from the screen edge, keeping keyboard avoidance.
        .ignoresSafeArea(.container, edges: palette.glass || landscape ? [] : .bottom)
    }

    private var tablet: Bool { UIDevice.current.userInterfaceIdiom == .pad }
    private var landscape: Bool { windowLayout.current?.compactLandscape == true }
    private var landscapeHeight: CGFloat { landscape ? windowLayout.current?.content.height ?? 0 : 0 }
    private var paneDetail: Bool { landscape && split }
    private var detailVisible: Bool { paneDetail && navigation.channelSheet.selected != nil }
    private var usesPaneLayout: Bool { tablet || landscape }
    private var headerHeight: CGFloat {
        if landscape { return palette.glass ? 48 : 52 }
        return palette.glass ? 52 : 64
    }
    private var welcomePane: Bool {
        usesPaneLayout && split && navigation.tab != 2 && !toolActive && !client.connected &&
            !NavigationSession(client.state).retrying(navigation.connection)
    }
    @State private var connectingID: UUID?

    private var split: Bool {
        windowLayout.current?.displayed(channelHome: usesPaneLayout || navigation.tab == 2 ||
            client.state.serverConnectionTarget != nil || NavigationSession(client.state).retrying(navigation.connection)) == .double
    }
    // The keyboard changes the viewport, never capacity or the saved choice.
    private var keyboardFocus: Bool {
        guard landscape, split, paneChatID != nil, !modalPresented, !welcomePane,
              let layout = windowLayout.current, viewportHeight > 0 else { return false }
        return viewportHeight < layout.content.height - 80
    }
    private var focused: Bool { split && !welcomePane && !detailVisible && (sidebarHidden || keyboardFocus) }
    private var sidebarAnimation: Animation? {
        reduceMotion ? nil : .easeInOut(duration: tablet ? 0.28 : 0.24)
    }
    private var animatesTalk: Bool {
        split && !keyboardFocus && !reduceMotion && !welcomePane && !toolActive && navigation.tab != 2 &&
            !(landscape && client.connected && !client.muted && client.needsMicrophonePermission) &&
            client.speech.mode == .pushToTalk && (privatePeer != nil || currentChat != nil)
    }
    private var settingsModal: Bool { nicknamePresented || avatarClearPresented || avatarSelection != nil }
    private var compactSettings: Bool {
        !split && navigation.tab == 2 && navigation.settingsSelected && !settingsModal && !toolActive
    }
    private var currentChat: Channel? {
        guard let id = client.currentChannel, client.state.serverConnectionTarget != nil else { return nil }
        return client.state.channels.first { $0.id == id }
    }
    private var showingFiles: Bool {
        guard let source = navigation.filesChannel, source == currentChat?.conversation,
              navigation.connection == client.state.serverConnectionTarget,
              client.channelFiles.open, let target = client.channelFileTarget else { return false }
        return target.channel == client.currentChannel && target.connection == navigation.connection
    }
    private var showingVolumes: Bool {
        navigation.userVolumesOpen && client.connected && navigation.connection == client.state.serverConnectionTarget
    }
    private var toolActive: Bool { navigation.serverEventsTarget != nil || showingFiles || showingVolumes }
    private var modalPresented: Bool { navigation.channelSheet.active || blocksSidebar }
    private var blocksSidebar: Bool {
        (navigation.channelSheet.active && !paneDetail) || channelDeleteRequest != nil ||
        editingChannel != nil || movingChannel != nil || childChannelCreation != nil || channelReport != nil ||
        deletingChannel != nil || channelDeleteError != nil || rootChannelCreation != nil || lockedChannel != nil ||
        memberReport != nil || showConnect || fileBrowser.presenting
    }
    private var chatCovered: Bool { modalPresented || toolActive }
    private func openFiles() {
        guard let channel = currentChat, navigation.connection == client.state.serverConnectionTarget,
              client.openChannelFiles() else { return }
        navigation.leaveTools()
        navigation.filesChannel = channel.conversation
        if split { navigation.drawerExpanded = false }
    }
    private func chooseSidebar(hidden: Bool) {
        client.endPushToTalk()
        // Only the toggle may reverse the motion while the sidebar slides in.
        sidebarOpening = !hidden && !reduceMotion
        // A touch that starts on a moving accessibility frame can land after
        // the slide finishes. Keep destructive actions out of that tap cycle.
        disconnectAfter = ProcessInfo.processInfo.systemUptime + (sidebarOpening ? 0.65 : 0)
        if hidden {
            navigation.drawerExpanded = false
            selectVisibleContent()
        }
        withAnimation(sidebarAnimation) { sidebarHidden = hidden }
    }

    private func selectTab(_ index: Int) {
        if detailVisible && index != navigation.tab {
            guard channelDeleteRequest == nil else { return }
            navigation.channelSheet.selected = nil
        }
        navigation.leaveTools()
        navigation.browse()
        navigation.tab = index
        if index == 2 && !split { navigation.settingsSelected = false }
    }

    private var privatePeer: Member? {
        guard navigation.connection == client.state.serverConnectionTarget ||
                NavigationSession(client.state).retrying(navigation.connection) else { return nil }
        return navigation.privateChatMember
    }

    private func selectVisibleContent() {
        guard !toolActive else { return }
        if navigation.tab == 2 { navigation.settingsSelected = true; return }
        if privatePeer != nil { navigation.privateSelected = true }
        else { navigation.channelChat = currentChat }
    }

    private func selectPrivate(_ member: Member) {
        guard navigation.connection == client.state.serverConnectionTarget,
              let peer = client.state.privateChatPeer(matching: member), let id = peer.conversation else { return }
        navigation.channelSheet.cancelAfterDismissal()
        let fromChat = !toolActive && navigation.tab != 2
        navigation.leaveTools()
        navigation.channelChat = nil
        navigation.privateSelected = true
        navigation.privateSource = navigation.tab
        if privatePeer?.conversation == id { return }
        if fromChat && usesPaneLayout && split { paneMotion.capture(to: id, fromPrivate: privatePeer != nil) }
        readings[id].editing = false
        readings[id].actions = false
        navigation.privateChatMember = peer
    }

    private func returnToChannel() {
        if usesPaneLayout && split { paneMotion.capture(to: currentChat?.conversation, fromPrivate: true) }
        if let id = privatePeer?.conversation { readings[id].editing = false }
        navigation.privateChatMember = nil
        navigation.privateSelected = false
        navigation.channelChat = currentChat
    }

    private func privatePage(_ peer: Member, embedded: Bool) -> some View {
        let id = peer.conversation ?? ""
        return ChatView(client: client, title: peer.name, conversation: id, member: peer,
                        embedded: embedded, windowed: windowLayout.windowed,
                        paneMotion: embedded && usesPaneLayout ? paneMotion : nil,
                        activePage: !chatCovered && embedded == split && privatePeer?.conversation == id,
                        showPTT: !embedded || (!keyboardFocus && (focused || animatesTalk)), reading: readings[id],
                        onInteraction: {
                            if split && !navigation.privateSelected && privatePeer?.conversation == id {
                                navigation.privateSelected = true
                            }
                        })
            .id(ChannelPageID(server: navigation.connection, conversation: id))
    }

    private var sidebarButton: some View {
        let settings = navigation.tab == 2
        let label = settings ? (focused ? "settings_panel_open" : "settings_panel_close")
                             : (focused ? "channel_panel_open" : "channel_panel_close")
        return Button {
            if keyboardFocus {
                UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
                if !sidebarHidden { return }
            }
            chooseSidebar(hidden: !focused)
        } label: {
            AppIcon(name: "panel-left", size: 24)
                .foregroundStyle(focused ? palette.text : palette.selectionMark)
                .frame(width: 48, height: 48).contentShape(Rectangle())
        }.buttonStyle(.plain)
            .accessibilityLabel(L10n.string(label))
            .accessibilityValue(L10n.string(focused ? "voice_drawer_collapsed" : "voice_drawer_expanded"))
            .accessibilityAddTraits(focused ? [] : .isSelected)
    }

    private var compactVoice: some View {
        HStack(spacing: 0) {
            Button {
                chooseSidebar(hidden: false)
                setDrawerExpanded(true)
            } label: {
                AppIcon(name: "waveform", size: 22).frame(width: 48, height: 48).contentShape(Rectangle())
            }.buttonStyle(.plain).accessibilityLabel(L10n.string("voice_drawer_expand"))
            audioButtons.buttonStyle(VoiceAudioButtonStyle(dragging: drawerBlocksClick, reduceMotion: reduceMotion))
        }
    }

    private var settingsTitle: String {
        switch navigation.settings {
        case .appearance: return L10n.string("settings_appearance")
        case .language: return L10n.string("settings_language")
        case .blocked: return L10n.string("members_blocked")
        case .about: return navigation.aboutPath.last?.paneTitle ?? L10n.string("settings_about")
        }
    }

    private var settingsChild: Bool {
        navigation.tab == 2 && !toolActive && navigation.settings == .about && !navigation.aboutPath.isEmpty
    }

    private var paneChatID: String? {
        guard usesPaneLayout, !toolActive, navigation.tab != 2 else { return nil }
        return privatePeer?.conversation ?? currentChat?.conversation
    }

    private var paneTitleTransition: AnyTransition {
        let fade: AnyTransition = reduceMotion ? .opacity :
            .opacity.combined(with: .offset(x: privatePeer == nil ? -12 : 12))
        return .asymmetric(insertion: fade.animation(.easeOut(duration: 0.13).delay(0.085)),
                           removal: fade.animation(.easeIn(duration: 0.10)))
    }

    private var paneHeader: some View {
        let files = showingFiles
        let fileTarget = client.channelFileTarget
        let events = navigation.serverEventsTarget
        let settings = navigation.tab == 2 && !toolActive
        let inset: CGFloat = 66
        return ZStack {
            Group {
                if settings {
                    Text(settingsTitle).font(.headline).lineLimit(1).padding(.horizontal, inset)
                        .accessibilityAddTraits(.isHeader)
                } else if showingVolumes || files || events != nil {
                    Text(L10n.string(showingVolumes ? "volume_title" : files ? "files_title" : "server_events_title"))
                        .font(.headline).lineLimit(1)
                        .padding(.horizontal, usesPaneLayout ? inset : focused ? 168 : 114).accessibilityAddTraits(.isHeader)
                } else if let peer = privatePeer {
                    ChatPeerTitle(member: peer, live: client.state.onlineMember(uid: peer.uid))
                        .padding(.horizontal, usesPaneLayout ? inset : focused ? 168 : 114).accessibilityAddTraits(.isHeader)
                } else {
                    Text(currentChat?.name ?? "").font(.headline).lineLimit(1)
                        .padding(.horizontal, usesPaneLayout ? inset : focused ? 168 : 58)
                        .accessibilityAddTraits(.isHeader)
                }
            }
            .id(paneChatID ?? paneRoute.name)
            .transition(paneTitleTransition)
            HStack(spacing: 0) {
                if !usesPaneLayout { sidebarButton }
                if settingsChild || (!settings && (toolActive || privatePeer != nil)) {
                    Button {
                        if settingsChild { navigation.aboutPath.removeLast() }
                        else if showingVolumes { navigation.userVolumesOpen = false }
                        else if files { fileBrowser.back(client, target: fileTarget) }
                        else if let events, navigation.serverEventsTarget == events { navigation.serverEventsTarget = nil }
                        else if !toolActive { returnToChannel() }
                    } label: {
                        AppIcon(name: "navigation-back", size: 24)
                            .frame(width: 44, height: 44).background(usesPaneLayout ? Color.clear : palette.selected, in: Circle())
                            .frame(width: 48, height: 48).contentShape(Rectangle())
                    }.buttonStyle(.plain).accessibilityLabel(L10n.string("action_back"))
                        .accessibilityIdentifier(files ? "files-back" : "pane-back")
                        .transition(reduceMotion ? .opacity : .opacity.combined(with: .offset(x: -8)))
                }
                Spacer(minLength: 0)
                if usesPaneLayout { sidebarButton }
                else if focused { compactVoice }
            }.padding(.horizontal, 14)
                .padding(.leading, focused && windowLayout.windowed ? 52 : 0)
        }
        .frame(height: headerHeight)
        .appGlass(palette).padding(.horizontal, palette.glass ? 12 : 0)
        .padding(.vertical, palette.glass ? (landscape ? 2 : 6) : 0)
    }

    private func channelPage(_ channel: Channel, embedded: Bool) -> some View {
        ChatView(client: client, title: channel.name, conversation: channel.conversation, channel: channel,
                 embedded: embedded, paneMotion: embedded && usesPaneLayout ? paneMotion : nil,
                 activePage: !chatCovered && embedded == split,
                 showPTT: !embedded || (!keyboardFocus && (focused || animatesTalk)), reading: readings[channel.conversation],
                 onInteraction: {
                     if split && privatePeer == nil && currentChat?.conversation == channel.conversation &&
                         navigation.channelChat?.conversation != channel.conversation {
                         navigation.channelChat = channel
                     }
                 })
            .id(ChannelPageID(server: client.state.serverConnectionTarget ?? navigation.connection, conversation: channel.conversation))
    }

    private func panes(_ proxy: GeometryProxy) -> some View {
        let layout = windowLayout.current
        let width = layout?.sidebarWidth ?? 320
        let welcome = !split && !client.connected && !client.busy && navigation.tab != 2 && windowLayout.current?.supportsTwo == true
        return HStack(spacing: 0) {
            homeLayout(bottomInset: proxy.safeAreaInsets.bottom)
                .frame(width: split ? width : nil)
                .frame(maxWidth: welcome ? 560 : split ? width : .infinity)
                .modifier(SidebarReveal(width: split ? width : nil, tablet: tablet, fraction: focused ? 0 : 1))
                .allowsHitTesting(!focused && !sidebarOpening)
                .hidePaneFromAccessibility(focused)
                .animation(sidebarAnimation, value: focused)
                .task(id: sidebarOpening) {
                    guard sidebarOpening else { return }
                    try? await Task.sleep(nanoseconds: tablet ? 300_000_000 : 260_000_000)
                    if !Task.isCancelled { sidebarOpening = false }
                }
            if split {
                palette.border.frame(width: focused ? 0 : 1)
                if welcomePane { welcomeDetail }
                else {
                    chatPane
                        .allowsHitTesting(!detailVisible)
                        .accessibilityElement(children: detailVisible ? .ignore : .contain)
                        .hideChannelBackground(detailVisible)
                }
            }
        }.frame(maxWidth: .infinity)
    }

    // Chat-to-chat motion is handled by ChatView. All tools share one level
    // above the current chat or settings page, regardless of folder depth.
    private var paneRoute: PaneRoute {
        if navigation.serverEventsTarget != nil { return PaneRoute("events", tool: true) }
        if showingVolumes { return PaneRoute("volumes", tool: true) }
        if showingFiles {
            let folders = client.channelFiles.path.split(separator: "/").count
            return PaneRoute("files", tool: true, depth: folders + (fileBrowser.showingInfo ? 1 : 0))
        }
        return PaneRoute(navigation.tab == 2 ? navigation.settings.rawValue : "chat")
    }

    private var chatPane: some View {
        VStack(spacing: 0) {
            if keyboardFocus && client.error != nil {
                HStack(spacing: 0) {
                    HomeErrorBanner(message: client.error) { client.error = nil }
                    paneHeader
                }
                if !palette.glass { Divider() }
            } else {
                paneHeader
                    .animation(.easeOut(duration: 0.2), value: paneChatID ?? paneRoute.name)
                if !palette.glass { Divider() }
                if focused { HomeErrorBanner(message: client.error) { client.error = nil } }
            }
            paneBody
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .modifier(PaneChange(route: paneRoute))
        }.frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    private var paneBody: some View {
        VStack(spacing: 0) {
            if navigation.tab == 2 && !toolActive {
                settingsPane
            } else if let target = navigation.serverEventsTarget {
                ServerEventsView(client: client, target: target, embedded: true, positions: eventPositions)
                    .frame(maxWidth: 760)
            } else if showingVolumes {
                UserVolumesDrawer(client: client, positions: volumePositions, embedded: true, onBack: { navigation.userVolumesOpen = false })
                    .frame(maxWidth: 760)
            } else if showingFiles {
                ChannelFilesDrawer(client: client, browser: fileBrowser, embedded: true)
                    .frame(maxWidth: 840)
            } else if let peer = privatePeer {
                privatePage(peer, embedded: true)
            } else if let channel = currentChat, navigation.connection == client.state.serverConnectionTarget {
                // Reconcile replaces the reading store on a new connection.
                // Mount only after that store belongs to this channel's server.
                channelPage(channel, embedded: true)
            } else {
                ProgressView().frame(maxWidth: .infinity, maxHeight: .infinity)
            }
            if focused && toolActive {
                PushToTalkBar(client: client, active: !modalPresented && !settingsModal).frame(maxWidth: 760)
            }
        }.frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    private var settingsPane: some View {
        VStack(spacing: 0) {
            NavigationView {
                settingsDetail(embedded: true)
            }.navigationViewStyle(.stack).id(navigation.settings)
            if focused {
                PushToTalkBar(client: client, active: !chatCovered && !settingsModal)
                    .frame(maxWidth: 760)
            }
        }.frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    private func settingsDetail(embedded: Bool) -> some View {
        let page = navigation.settings
        let path = Binding(get: { page == .about ? navigation.aboutPath : [] }, set: { steps in
            // Ignore a disappearing stack's pop callbacks during a host change.
            guard navigation.tab == 2, !toolActive, navigation.settings == .about, embedded == split else { return }
            navigation.aboutPath = steps
            navigation.settingsSelected = true
        })
        let controls = embedded && !usesPaneLayout ? SettingsControls(
            leading: AnyView(sidebarButton),
            trailing: focused && client.connected ? AnyView(compactVoice) : nil
        ) : nil
        return Group {
            switch page {
            case .appearance: AppearancePage()
            case .language: SettingsDetailPage(page: .language)
            case .blocked: BlockedMembers(client: client)
            case .about: SettingsDetailPage(page: .about)
            }
        }
        .modifier(SettingsToolbar())
        .environment(\.settingsContext, SettingsContext(path: path, controls: controls, tablet: embedded && usesPaneLayout,
                      positions: settingsScroll, key: page.rawValue, interacted: {
                          if embedded && !navigation.settingsSelected { navigation.settingsSelected = true }
                      }))
    }

    private var settingsLink: some View {
        NavigationLink(isActive: Binding(get: { compactSettings }, set: { showing in
            guard !showing && compactSettings else { return }
            navigation.settingsSelected = false
            if navigation.settings == .about { navigation.aboutPath = [] }
        })) {
            if !split { settingsDetail(embedded: false) }
        } label: { EmptyView() }
        .accessibilityHidden(true)
    }

    var body: some View {
        GeometryReader { proxy in
            panes(proxy)
                .modifier(TalkTransition(client: client, enabled: animatesTalk, focused: focused,
                                         sidebarOpening: sidebarOpening, animatableData: focused ? 1 : 0))
                .animation(animatesTalk ? sidebarAnimation : nil, value: focused)
                .onAppear { viewportHeight = proxy.size.height }
                .onChange(of: proxy.size.height) { viewportHeight = $0 }
        }
        .environment(\.phoneLandscapeHeight, landscapeHeight)
        .foregroundStyle(palette.text)
        .background(palette.background.ignoresSafeArea())
        .background(privateChatLink)
        .background(settingsLink)
        .background(ChannelFilePresentation(client: client, browser: fileBrowser))
        .onChange(of: toolActive) { active in
            if active && detailVisible && channelDeleteRequest == nil { navigation.channelSheet.selected = nil }
        }
        .onChange(of: fileBrowser.presenting) { if $0 { client.endPushToTalk() } }
        .onChange(of: client.channelFiles.open) { if !$0 { navigation.filesChannel = nil } }
        .onReceive(client.$mentionRoute.compactMap { $0 }.receive(on: RunLoop.main)) { route in
            guard client.mentionRoute == route else { return }
            client.mentionRoute = nil
            guard route.connection == client.state.serverConnectionTarget,
                  let channel = currentChat, channel.conversation == route.conversation else {
                client.showError(.key("error_channel_unavailable"))
                return
            }
            navigation.drawerExpanded = false
            navigation.channelSheet.selected = nil
            selectTab(0)
            navigation.privateChatMember = nil
            navigation.channelChat = channel
            client.mentionJump = route
        }
        .onReceive(client.$pokeRoute.compactMap { $0 }.receive(on: RunLoop.main)) { notice in
            guard client.pokeRoute?.id == notice.id else { return }
            client.pokeRoute = nil
            guard client.state.serverConnectionTarget == notice.connection,
                  !client.isBlocked(notice.uid), let peer = client.state.onlineMember(uid: notice.uid),
                  peer.id != client.state.ownClient else {
                client.showError(.key("error_user_connection_changed"))
                return
            }
            if navigation.tab != 2 && !toolActive && privatePeer?.uid == peer.uid && (split || navigation.privateSelected) { return }
            if let channel = navigation.channelSheet.selected {
                openChannelMemberChat(peer, channelID: channel.id, connection: notice.connection)
            } else {
                navigation.channelChat = nil
                navigation.drawerExpanded = false
                if navigation.tab == 2 { selectTab(1) }
                selectPrivate(peer)
            }
        }
        // A channel list refresh must not pop an active conversation with its source card.
        .background {
            NavigationLink(isActive: Binding(get: {
                !split && navigation.tab != 2 && privatePeer == nil && !chatCovered && navigation.channelChat != nil
            }, set: { if !$0 && !split && !chatCovered {
                if let id = navigation.channelChat?.conversation { readings[id].editing = false }
                navigation.channelChat = nil
            } })) {
                if !split, let channelChat = navigation.channelChat {
                    channelPage(currentChat ?? channelChat, embedded: false)
                        .environment(\.phoneLandscapeHeight, landscapeHeight)
                }
            } label: { EmptyView() }
            .accessibilityHidden(true)
        }
        .background {
            NavigationLink(isActive: Binding(get: { !split && navigation.serverEventsTarget != nil }, set: {
                if !$0 && !split { navigation.serverEventsTarget = nil }
            })) {
                if !split, let target = navigation.serverEventsTarget {
                    ServerEventsView(client: client, target: target, positions: eventPositions)
                }
            } label: { EmptyView() }
            .accessibilityHidden(true)
        }
        .onChange(of: client.state.connectionId) { id in
            eventPositions = PaneScrollPositions()
            if navigation.serverEventsTarget?.connectionId != id { navigation.serverEventsTarget = nil }
        }
        .onChange(of: client.serverEventLog.serverId) { id in
            if navigation.serverEventsTarget?.serverId != id { navigation.serverEventsTarget = nil }
        }
        .overlay {
            ChannelPrivateChatSource(transition: channelPrivateChatTransition)
                .ignoresSafeArea()
                .allowsHitTesting(false)
                .accessibilityHidden(true)
        }
        .onAppear { drawerWasSplit = split }
        .onChange(of: split) { wide in
            drawerWasSplit = wide
            if showingFiles || showingVolumes { navigation.drawerExpanded = !wide }
            if wide && focused { selectVisibleContent() }
            if !wide && !showingFiles && !showingVolumes && (navigation.channelChat != nil || navigation.privateSelected) { client.endPushToTalk() }
        }
        .onChange(of: client.state.currentChannelConversation) { current in
            if navigation.filesChannel != current { navigation.filesChannel = nil }
            if navigation.tab != 2, privatePeer == nil, let currentChat, focused || navigation.channelChat != nil {
                if !split && navigation.channelChat?.id == currentChat.id && navigation.channelChat?.conversation != currentChat.conversation {
                    navigation.channelChat = nil
                } else { navigation.channelChat = currentChat }
            }
        }
        .onChange(of: NavigationSession(client.state)) { _ in
            // Management commands belong to the live snapshot. Chat and the
            // drawer can survive an automatic retry of the same connection.
            if navigation.reconcile(client.state) {
                readings = ConversationReadings()
                drawerBlocksClick = false
                channelPrivateChatTransition.clear()
            }
            if focused { selectVisibleContent() }
            editingChannel = nil; navigation.channelSheet.selected = nil
            navigation.channelSheet.cancelAfterDismissal()
            channelReport = nil; memberReport = nil
            lockedChannel = nil; channelPassword = ""
            rootChannelCreation = nil; childChannelCreation = nil; movingChannel = nil
            deletingChannel = nil; channelDeleteRequest = nil; channelDeleteError = nil; channelToReveal = nil
        }
        .navigationTitle(navigation.tab == 2 ? L10n.string("tab_settings") : "")
        .onChange(of: navigation.tab) { _ in client.endPushToTalk() }
        .onChange(of: client.busy) { if !$0 { connectingID = nil } }
        .onChange(of: showConnect) { _ in client.endPushToTalk() }
        .onChange(of: editingBookmark?.id) { _ in client.endPushToTalk() }
        .onChange(of: navigation.channelSheet.selected?.id) { _ in client.endPushToTalk() }
        .onChange(of: rootChannelCreation?.id) { _ in client.endPushToTalk() }
        .onChange(of: compactSettings) { if $0 { client.endPushToTalk() } }
        .onChange(of: nicknamePresented) { _ in client.endPushToTalk() }
        .onChange(of: avatarSelection?.id) { _ in client.endPushToTalk() }
        .onChange(of: avatarClearPresented) { _ in client.endPushToTalk() }
        .navigationBarHidden(true)
        .sheet(isPresented: $showConnect) { ConnectView(client: client) }
        .sheet(item: $memberReport) { ReportForm(client: client, target: $0) }
        .onChange(of: memberReport?.id) { _ in client.endPushToTalk() }
        .sheet(item: $editingBookmark) { bookmark in ConnectView(client: client, bookmark: bookmark) }
        .modifier(ChannelPresentation(channel: $navigation.channelSheet.selected, docked: tablet || paneDetail,
                                      sidebarWidth: paneDetail ? windowLayout.current?.sidebarWidth : nil,
                                      bottomInset: windowLayout.current?.insets.bottom ?? 0,
                                      locked: channelDeleteRequest != nil, onDismiss: channelDetailDidDismiss) { channel in
            channelDetail(channel)
        })
        .sheet(item: $rootChannelCreation) { selection in
            ChannelCreateView(client: client, selection: selection) { id in
                rootChannelCreation = nil; channelToReveal = id
            }
        }
        .alert(L10n.string("channel_password"), isPresented: Binding(get: { lockedChannel != nil }, set: { if !$0 { lockedChannel = nil } })) {
            SecureField(L10n.string("password"), text: $channelPassword)
            Button(L10n.string("action_join")) {
                if let lockedChannel, let channel = liveChannel(lockedChannel) {
                    client.join(channel, password: channelPassword)
                }
                channelPassword = ""; lockedChannel = nil
            }
            Button(L10n.string("action_cancel"), role: .cancel) { channelPassword = ""; lockedChannel = nil }
        }
    }
    private func channelDetail(_ channel: Channel) -> some View {
        let current = client.state.channels.first { $0.conversation == channel.conversation && $0.id == channel.id } ?? channel
        let members = client.state.clients.filter { $0.channel == channel.id }
        let connection = client.state.serverConnectionTarget
        let layout = Self.channelSheetLayout(memberHeight: channelMemberListHeight, viewportHeight: viewportHeight)
        let canJoin = client.connected && client.currentChannel != channel.id && channelDeleteRequest == nil
        return VStack(spacing: 16) {
            HStack {
                ChannelIcon(channel: current, size: 28)
                Text(current.name).font(.title3.bold()).lineLimit(1)
                Spacer(minLength: 0)
                if channelDeleteRequest != nil {
                    ProgressView().frame(width: 44, height: 44)
                } else if let target = client.state.serverConnectionTarget {
                    let menuLanguage = language.selection == .system ? language.systemLanguage : language.selection
                    ChannelManagementMenu(items: .init(target: target, channelID: channel.id,
                        canEdit: current.canEdit != false, canDelete: current.canDelete != false, language: menuLanguage)) {
                        manageChannel($0, id: channel.id, target: target)
                    }.frame(width: 44, height: 44)
                }
                Button(L10n.string("action_close")) { navigation.channelSheet.selected = nil }
                    .foregroundColor(tablet || paneDetail ? palette.accent : nil)
                    .disabled(channelDeleteRequest != nil)
            }.frame(height: 44)
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    if let description = current.description, !description.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                        Text(description).font(.subheadline).foregroundStyle(palette.muted)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    if members.isEmpty {
                        Text(L10n.string("channel_no_members")).foregroundStyle(palette.muted).frame(maxWidth: .infinity, minHeight: 52)
                    } else {
                        ForEach(members) { member in
                            if let connection, member.id != client.state.ownClient, channelDeleteRequest == nil {
                                let row = memberRow(member)
                                    .modifier(MemberActions(client: client, member: member, report: $channelReport, inChannelSheet: true))
                                if member.conversation != nil {
                                    Button {
                                        openChannelMemberChat(member, channelID: channel.id, connection: connection)
                                    } label: { row }.buttonStyle(.plain)
                                } else { row }
                            } else { memberRow(member) }
                        }
                    }
                }
                .background(ChannelMemberListPanObserver(isPanning: $channelMemberListPanning)
                    .allowsHitTesting(false).accessibilityHidden(true))
                .background(GeometryReader { proxy in
                    Color.clear.preference(key: ChannelMemberListHeightKey.self, value: proxy.size.height)
                })
                // Leave room for UIKit's expanding highlight inside the scroll clip.
                .padding(.horizontal, 12)
            }
            .padding(.horizontal, -12)
            // In the pane only the list yields space to the measured header and action.
            .frame(minHeight: paneDetail ? 0 : layout.list, maxHeight: layout.list)
            .id(paneDetail ? channel.conversation : nil)
            Button { navigation.channelSheet.selected = nil; join(current) } label: {
                Text(L10n.string("channel_join")).font(.headline)
                    .foregroundColor((tablet || paneDetail) && canJoin ? palette.onFill : nil)
                    .frame(maxWidth: .infinity, minHeight: 56)
            }
                .appProminent(palette)
                .buttonBorderShape(.roundedRectangle(radius: palette.cardRadius))
                .frame(maxWidth: .infinity)
                .disabled(!canJoin)
        }
        .padding(20)
        .frame(maxWidth: paneDetail ? .infinity : 580)
        .background {
            if !tablet && !paneDetail {
                ChannelPrivateChatSheetAnchor(transition: channelPrivateChatTransition)
                    .allowsHitTesting(false).accessibilityHidden(true)
            }
        }
        .channelSheetBackground(palette.background, height: layout.sheet, docked: tablet || paneDetail)
        .onPreferenceChange(ChannelMemberListHeightKey.self) { height in
            guard navigation.channelSheet.selected?.id == channel.id, abs(height - channelMemberListHeight) > 0.5 else { return }
            withAnimation(.easeInOut(duration: 0.2)) { channelMemberListHeight = height }
        }
        .task(id: current.description == nil ? current.conversation : nil) {
            if current.description == nil, let target = client.state.serverConnectionTarget,
               navigation.channelSheet.beginDescriptionRequest(for: current) {
                try? client.channelCommand("description", target: target, channel: current.id, request: UUID().uuidString)
            }
        }
        .onChange(of: client.state.channels.contains { $0.id == channel.id && $0.conversation == channel.conversation }) { present in
            if !present {
                editingChannel = nil; childChannelCreation = nil; movingChannel = nil
                channelDeleteRequest = nil; navigation.channelSheet.selected = nil
            }
        }
        .onChange(of: client.channelCommandResults["delete"]) { result in
            guard let result, result.requestId == channelDeleteRequest else { return }
            channelDeleteRequest = nil
            if let error = result.error { channelDeleteError = L10n.coreError(error, detail: result.detail) }
            else { navigation.channelSheet.selected = nil }
        }
        .alert(L10n.string("channel_delete_title"), isPresented: Binding(
            get: { deletingChannel != nil }, set: { if !$0 { deletingChannel = nil } }
        ), presenting: deletingChannel) { selection in
            Button(L10n.string("action_delete"), role: .destructive) { deleteChannel(selection) }
            Button(L10n.string("action_cancel"), role: .cancel) {}
        } message: { selection in
            Text(L10n.format("channel_delete_message", selection.channel.name))
        }
        .alert(L10n.string("error_channel_delete_failed"), isPresented: Binding(
            get: { channelDeleteError != nil }, set: { if !$0 { channelDeleteError = nil } }
        )) {
            Button(L10n.string("action_close"), role: .cancel) {}
        } message: { Text(channelDeleteError ?? "") }
        .overlay(alignment: .top) { PokeBanner(client: client) }
        .sheet(item: $channelReport) { ReportForm(client: client, target: $0) }
        .sheet(item: $editingChannel) { selection in
            ChannelEditView(client: client, selection: selection)
        }
        .sheet(item: $childChannelCreation) { selection in
            ChannelCreateView(client: client, selection: selection) { id in
                childChannelCreation = nil; navigation.channelSheet.selected = nil; channelToReveal = id
            }
        }
        .sheet(item: $movingChannel) { selection in
            ChannelMoveView(client: client, selection: selection)
        }
        .interactiveDismissDisabled(channelDeleteRequest != nil)
    }

    private var bookmarkList: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 12) {
                PageTitle(key: "bookmarks_title").padding(.horizontal, PageTitle.inset)
                ForEach(client.bookmarks) { bookmark in
                    HStack {
                        Button {
                            if welcomePane { connectingID = bookmark.id }
                            client.connectBookmark(bookmark)
                        } label: {
                            HStack(spacing: 12) {
                                Avatar(name: bookmark.title).accessibilityHidden(true)
                                VStack(alignment: .leading, spacing: 5) {
                                    Text(bookmark.title).font(.headline)
                                    Text(bookmark.address).font(.caption).foregroundStyle(palette.muted)
                                }
                                Spacer()
                            }.frame(minHeight: 64).contentShape(Rectangle())
                        }.buttonStyle(.plain).disabled(client.connected || client.busy)
                        Menu {
                            Button { editingBookmark = bookmark } label: {
                                Label { Text(L10n.string("action_edit")) } icon: { AppIcon(name: "pencil", scaledSize: 24) }
                            }
                            Button(role: .destructive) { deletingBookmark = bookmark } label: {
                                Label { Text(L10n.string("action_delete")) } icon: { AppIcon(name: "trash", scaledSize: 24, originalTint: palette.menuDestructive) }
                            }
                        } label: { AppIcon(name: "more", scaledSize: 24).frame(width: 44, height: 44) }
                        .accessibilityLabel(L10n.format("bookmark_manage", bookmark.title))
                        .confirmationDialog(L10n.format("bookmark_delete_message", bookmark.title), isPresented: Binding(
                            get: { deletingBookmark?.id == bookmark.id },
                            set: { if !$0 && deletingBookmark?.id == bookmark.id { deletingBookmark = nil } }
                        ), titleVisibility: .visible) {
                            Button(L10n.string("bookmark_delete_title"), role: .destructive) {
                                guard client.bookmarks.contains(where: { $0.id == bookmark.id && $0.address == bookmark.address }) else { return }
                                client.deleteBookmark(bookmark)
                                deletingBookmark = nil
                            }
                        }
                    }.padding(12)
                        .background(welcomePane && client.busy && connectingID == bookmark.id ? palette.selected : palette.card)
                        .clipShape(RoundedRectangle(cornerRadius: palette.cardRadius)).padding(.horizontal, 16)
                }
                Button { showConnect = true } label: { Label { Text(L10n.string("bookmark_add_server")) } icon: { AppIcon(name: "plus", scaledSize: 18) } }
                    .padding(.vertical, 12).padding(.horizontal, 16)
                if client.connected {
                    Text(L10n.string("bookmark_disconnect_first")).font(.footnote).foregroundStyle(palette.muted)
                        .padding(.horizontal, 16)
                }
            }.padding(.top, PageTitle.inset).padding(.bottom, 16)
            .background(HomeListProbe(offsets: bannerOffsets).allowsHitTesting(false))
        }.background(palette.background)
    }
    private var welcomeDetail: some View {
        Group {
            if client.busy {
                VStack(spacing: 18) {
                    ProgressView()
                    Text(L10n.string(client.reconnecting ? "status_reconnecting" : "status_connecting_server"))
                    if let name = client.bookmarks.first(where: { $0.id == connectingID })?.title {
                        Text(name).font(.headline).lineLimit(2)
                    }
                    Button(L10n.string("action_cancel")) { client.disconnect() }.frame(minHeight: 48)
                }.padding(24).multilineTextAlignment(.center)
            } else { empty }
        }.frame(maxWidth: .infinity, maxHeight: .infinity)
    }
    private var empty: some View {
        GeometryReader { space in
            ScrollView {
                VStack(spacing: 16) {
                    AppIcon(name: "headphones", size: 52).foregroundStyle(palette.muted)
                    Text(L10n.string("empty_title")).font(.system(size: 20, weight: .heavy)).multilineTextAlignment(.center)
                    Text(L10n.string("empty_message")).font(.subheadline).foregroundStyle(palette.muted).multilineTextAlignment(.center)
                    if !welcomePane || client.bookmarks.isEmpty {
                        Button { showConnect = true } label: { Label { Text(L10n.string("action_connect_server")) } icon: { AppIcon(name: "plus", scaledSize: 18) }.padding(.vertical, 5) }
                            .appProminent(palette).clipShape(Capsule()).padding(.top, 8)
                    }
                }.padding(24).frame(maxWidth: .infinity, minHeight: space.size.height)
            }
        }
    }
    private var channels: some View {
        let blockedIDs = Set(client.state.clients.filter { isBlockedMember($0) }.map(\.id))
        return ScrollViewReader { reader in
        ScrollView {
            LazyVStack(alignment: .leading, spacing: landscape ? 5 : 9) {
                if !landscape {
                    HStack {
                        PageTitle(key: "tab_channels")
                            .padding(.top, PageTitle.inset)
                            // Align the button with the text inside the title's asymmetric padding.
                            .alignmentGuide(VerticalAlignment.center) { dimensions in
                                dimensions[VerticalAlignment.center] + (PageTitle.inset - PageTitle.bottomSpacing) / 2
                            }
                        Spacer(minLength: 0)
                        if let target = client.state.serverConnectionTarget {
                            Button { createRootChannel(target) } label: {
                                Label { Text(L10n.string("channel_create_title")) } icon: { AppIcon(name: "plus", scaledSize: 18) }
                                    .frame(minHeight: 44)
                                    .contentShape(Rectangle())
                            }.foregroundStyle(palette.accent)
                        }
                    }
                }
                ForEach(client.orderedChannels, id: \.channel.id) { entry in
                    let channel = entry.channel
                    if let spacer = channel.spacer {
                        let text = spacer.alignment == .repeatFill && !spacer.text.isEmpty
                            ? String(repeating: spacer.text, count: max(1, 48 / spacer.text.count)) : spacer.text
                        let alignment: Alignment = spacer.alignment == .center ? .center : spacer.alignment == .right ? .trailing : .leading
                        Text(text).font(.system(size: 15, weight: .semibold)).lineLimit(1)
                            .frame(maxWidth: .infinity, minHeight: 48, alignment: alignment)
                            .padding(.horizontal, 10).padding(.vertical, landscape ? 3 : 10).padding(.leading, 4)
                            .background(palette.card).clipShape(RoundedRectangle(cornerRadius: palette.cardRadius))
                            .padding(.leading, CGFloat(min(entry.depth, 4)) * 10)
                            .accessibilityLabel(spacer.text).accessibilityHidden(spacer.text.isEmpty)
                            .allowsHitTesting(false)
                    } else {
                        ChannelCard(blockedIDs: blockedIDs, channel: channel, members: client.state.clients.filter { $0.channel == channel.id },
                                    selected: client.currentChannel == channel.id, unread: client.channelUnread(channel),
                                    mentioned: client.unread.mentionIds?[channel.conversation]?.isEmpty == false, embedded: usesPaneLayout && split) {
                            UIImpactFeedbackGenerator(style: .light).impactOccurred()
                            showChannel(channel)
                        } onChat: {
                            guard navigation.channelChat == nil || toolActive,
                                  client.state.currentChannelConversation == channel.conversation else { return }
                            if usesPaneLayout && split && !toolActive && privatePeer != nil {
                                paneMotion.capture(to: channel.conversation, fromPrivate: true)
                            }
                            navigation.leaveTools()
                            navigation.privateChatMember = nil
                            navigation.privateSelected = false
                            navigation.channelChat = channel
                        }
                            .padding(.leading, CGFloat(min(entry.depth, 4)) * 10)
                    }
                }
            }
            .padding(.horizontal, PageTitle.inset).padding(.top, landscape ? 6 : 0).padding(.bottom, PageTitle.inset)
            .modifier(ShrinkingList(count: client.state.channels.count))
            .background(HomeListProbe(offsets: bannerOffsets).allowsHitTesting(false))
        }
        .simultaneousGesture(DragGesture(minimumDistance: 10).onChanged { _ in
            if split { navigation.browse() }
        }, including: split ? .all : .subviews)
        .task(id: channelToReveal) {
            guard let id = channelToReveal else { return }
            await Task.yield()
            guard !Task.isCancelled else { return }
            reader.scrollTo(id, anchor: .center)
            channelToReveal = nil
        }
        }
    }
    private func openChannelMemberChat(_ member: Member, channelID: UInt64, connection: ServerConnectionTarget) {
        guard !channelMemberListPanning, let presentationID = navigation.channelSheet.presentationID else { return }
        let snapshot = client.state
        guard snapshot.serverConnectionTarget == connection else { return }
        var next = navigation.channelSheet
        guard next.preparePrivateChat(member, channelID: channelID, snapshot: snapshot) else { return }
        if tablet || paneDetail {
            next.selected = nil
            navigation.channelSheet = next
            return
        }
        if !split { channelPrivateChatTransition.capture() }
        navigation.channelSheet = next
        let startsNativeDismissal = channelPrivateChatTransition.dismissSheet {
            guard navigation.channelSheet.presentationID == presentationID else { return }
            navigation.channelSheet.selected = nil
            channelDetailDidDismiss()
        }
        if !startsNativeDismissal {
            var transaction = Transaction(animation: nil)
            transaction.disablesAnimations = true
            withTransaction(transaction) { navigation.channelSheet.selected = nil }
        }
    }

    private func channelDetailDidDismiss() {
        // UIKit completion and SwiftUI onDismiss can both report the same dismissal.
        guard navigation.channelSheet.active, navigation.channelSheet.selected == nil else { return }
        let next = navigation.channelSheet.didDismiss(snapshot: client.state)
        guard client.connected, navigation.tab == 0 else { channelPrivateChatTransition.clear(); return }
        switch next {
        case .channel(let channel):
            channelPrivateChatTransition.clear()
            showChannel(channel)
        case .privateChat(let member, _):
            if split { channelPrivateChatTransition.clear() } else { channelPrivateChatTransition.moveToSource() }
            selectPrivate(member)
        case nil:
            channelPrivateChatTransition.clear()
        }
    }

    private var privateChatLink: some View {
        NavigationLink(isActive: Binding(
            get: { !split && !toolActive && navigation.tab != 2 && navigation.privateSelected && privatePeer != nil },
            set: {
                if !$0 && !split && !toolActive && navigation.privateSelected {
                    if let id = privatePeer?.conversation { readings[id].editing = false }
                    navigation.tab = navigation.privateSource
                    navigation.privateSelected = false
                    navigation.privateChatMember = nil
                    channelPrivateChatTransition.clear()
                }
            }
        )) {
            if !split, let privateChatMember = privatePeer {
                privatePage(privateChatMember, embedded: false)
                    .environment(\.phoneLandscapeHeight, landscapeHeight)
                    .background {
                        ChannelPrivateChatArrival(transition: channelPrivateChatTransition)
                            .allowsHitTesting(false)
                            .accessibilityHidden(true)
                    }
            }
        } label: {
            EmptyView()
        }
        .accessibilityHidden(true)
    }
    private var members: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: landscape || palette.glass ? 6 : 16) {
                PageTitle(key: "tab_members").padding(.horizontal, PageTitle.inset)
                ForEach(client.state.clients) { member in
                    listMemberRow(member)
                }
            }
            .padding(.top, PageTitle.inset).padding(.bottom, 16)
            .modifier(ShrinkingList(count: client.state.clients.count))
            .background(HomeListProbe(offsets: bannerOffsets).allowsHitTesting(false))
        }
        .simultaneousGesture(DragGesture(minimumDistance: 10).onChanged { _ in
            if split { navigation.browse() }
        }, including: split ? .all : .subviews)
    }
    @ViewBuilder private func listMemberRow(_ member: Member) -> some View {
        if member.id == client.state.ownClient {
            memberRow(member, isSelf: true).memberSurface(palette).padding(.horizontal, 16)
        } else {
            let row = memberRow(member, showUnread: member.conversation != nil)
                .memberSurface(palette)
                .modifier(MemberActions(client: client, member: member, report: $memberReport, sourceChannel: nil))
            Group {
                if member.conversation != nil {
                    let owner = client.state.serverConnectionTarget
                    Button {
                        guard owner == client.state.serverConnectionTarget else { return }
                        selectPrivate(member)
                    } label: { row }.buttonStyle(.plain)
                } else { row }
            }
            .padding(.horizontal, 16)
        }
    }

    private func isBlockedMember(_ member: Member) -> Bool {
        member.id != client.state.ownClient && client.isBlocked(member.uid)
    }

    @ViewBuilder private func memberRow(_ m: Member, showUnread: Bool = false, isSelf: Bool = false) -> some View {
        if isBlockedMember(m) {
            HStack(spacing: 12) {
                BlockedAvatar().accessibilityHidden(true)
                Text(L10n.string("blocked_user")).foregroundStyle(palette.disconnect).lineLimit(1)
            }
            .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
            .contentShape(Rectangle())
        } else {
            visibleMemberRow(m, showUnread: showUnread, isSelf: isSelf)
        }
    }

    private func visibleMemberRow(_ m: Member, showUnread: Bool, isSelf: Bool) -> some View {
        let visibleBadges = m.badges.filter { $0.iconPath != nil }.prefix(4)
        let channelGroupIcon = m.channelGroupIcon?.canDisplay == true ? m.channelGroupIcon : nil
        let visibleGroupIcons = m.serverGroupIcons.filter(\.canDisplay)
            .prefix(max(0, 5 - visibleBadges.count - (channelGroupIcon == nil ? 0 : 1)))
        return HStack(spacing: 12) {
            Avatar(name: m.name, path: m.avatarPath, speaking: m.speaking, member: m)
                .accessibilityHidden(true)
                .overlay(alignment: .topTrailing) {
                    if showUnread { UnreadBadge(count: client.privateUnread(m)).offset(x: 5, y: -5) }
                }
            memberName(m, isSelf: isSelf)
            Spacer(minLength: 8)
            if !visibleGroupIcons.isEmpty || !visibleBadges.isEmpty || channelGroupIcon != nil {
                HStack(spacing: 3) {
                    ForEach(visibleGroupIcons) { group in
                        GroupIconImage(icon: group)
                    }
                    ForEach(visibleBadges) { badge in
                        if let path = badge.iconPath {
                            LocalImage(path: path)
                                .frame(width: 18, height: 18)
                                .clipShape(RoundedRectangle(cornerRadius: 3))
                                .accessibilityLabel(badge.name)
                        }
                    }
                    if let channelGroupIcon { GroupIconImage(icon: channelGroupIcon) }
                }.fixedSize()
            }
        }
        .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
        .contentShape(Rectangle())
    }
    @ViewBuilder private func memberName(_ m: Member, isSelf: Bool) -> some View {
        if isSelf {
            HStack(alignment: .firstTextBaseline, spacing: 0) {
                Text(m.name).lineLimit(1).truncationMode(.tail)
                Text(L10n.string("member_self_suffix")).foregroundStyle(palette.muted)
                    .lineLimit(1).truncationMode(.tail).layoutPriority(1)
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(m.accessibilityLabel + L10n.string("member_self_suffix"))
        } else {
            Text(m.name).lineLimit(1).truncationMode(.tail).accessibilityLabel(m.accessibilityLabel)
        }
    }

    private func settingsEntry(_ page: HomeNavigation.Settings, _ key: String, value: String? = nil) -> some View {
        let selected = split && !toolActive && navigation.settings == page
        return Button {
            navigation.leaveTools()
            navigation.selectSettings(page)
        } label: {
            SettingsEntry(title: L10n.string(key), value: value, selected: selected)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
        .accessibilityIdentifier("settings-" + page.rawValue)
    }

    private var settings: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                PageTitle(key: "tab_settings").padding(.horizontal, PageTitle.inset)
                VStack(alignment: .leading, spacing: 24) {
                    VStack(alignment: .leading, spacing: 10) {
                        Text(L10n.string("profile_title")).font(.footnote).foregroundStyle(palette.muted)
                        ProfileCard(nickname: client.profile.nickname, preview: client.avatarPreview,
                                    subtitle: L10n.string(client.avatarIntent == "clear" ? "avatar_cleared_local" : (client.avatarPreview == nil ? "avatar_none" : "avatar_local"))) {
                            UISelectionFeedbackGenerator().selectionChanged()
                            nicknamePresented = true
                        }
                        HStack {
                            Button(role: .destructive) {
                                UISelectionFeedbackGenerator().selectionChanged()
                                avatarClearPresented = true
                            } label: {
                                Text(L10n.string("avatar_remove"))
                                    .font(.body)
                                    .frame(minWidth: 48, minHeight: 48, alignment: .leading)
                                    .contentShape(Rectangle())
                            }
                                .buttonStyle(.plain)
                                .foregroundStyle(palette.disconnect)
                                .opacity(client.avatarClearingLocally || client.avatarStatus == "clearing" ? 0.38 : 1)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .disabled(client.avatarClearingLocally || client.avatarStatus == "clearing")
                                .avatarClearConfirmation(isPresented: $avatarClearPresented, connected: client.connected, clear: client.clearAvatar)
                            Spacer(minLength: 12)
                            Button(L10n.string(client.avatarPreview == nil ? "avatar_choose" : "avatar_change")) {
                                UISelectionFeedbackGenerator().selectionChanged()
                                avatarSelection = AvatarSelectionRequest(id: client.beginAvatarSelection())
                            }
                            .buttonStyle(.plain).foregroundStyle(palette.accent)
                            .frame(minWidth: 48, minHeight: 48, alignment: .trailing)
                            .accessibilityHint(L10n.string("avatar_choose_hint"))
                        }
                        if let detail = client.avatarCleanupDetail { Text(detail).font(.footnote).foregroundStyle(palette.disconnect) }
                        if ["checking", "uploading", "clearing", "failed", "clear_failed", "clear_save_failed"].contains(client.avatarStatus) {
                            Text(L10n.string("avatar_\(client.avatarStatus)")
                                 + (["failed", "clear_failed", "clear_save_failed"].contains(client.avatarStatus) ? client.avatarDetail.map { ": \($0)" } ?? "" : ""))
                                .font(.footnote)
                                .foregroundStyle(["failed", "clear_failed", "clear_save_failed"].contains(client.avatarStatus) ? palette.disconnect : palette.muted)
                        }
                    }
                    .avatarSelectionSheet(selection: $avatarSelection)
                    .sheet(isPresented: $nicknamePresented) { NicknameEditor(client: client) }
                    Group {
                        Toggle(L10n.string("settings_microphone"), isOn: Binding(get: { !client.microphoneMuted }, set: { value in Task { await client.setAudio(input: !value) } })).disabled(client.audioBusy || client.deafened)
                        Toggle(L10n.string("settings_listening"), isOn: Binding(get: { !client.deafened }, set: { value in Task { await client.setAudio(output: !value) } })).disabled(client.audioBusy)
                        VStack(alignment: .leading, spacing: 4) {
                            Toggle(L10n.string("settings_receive_agc"), isOn: Binding(get: { client.receiveAgc }, set: client.setReceiveAgc))
                                .accessibilityIdentifier("receive-agc")
                            Text(L10n.string("settings_receive_agc_help")).font(.footnote).foregroundStyle(palette.muted)
                        }
                        VStack(alignment: .leading, spacing: 12) {
                            Text(L10n.string("settings_speech_mode"))
                            VStack(spacing: 0) {
                                ForEach(SpeechMode.allCases, id: \.self) { mode in
                                    if mode != SpeechMode.allCases.first {
                                        Rectangle().fill(palette.border).frame(height: 1).padding(.leading, 16)
                                    }
                                    Button {
                                        guard mode != client.speech.mode else { return }
                                        UISelectionFeedbackGenerator().selectionChanged()
                                        client.setSpeechMode(mode)
                                    } label: {
                                        HStack {
                                            Text(mode.title)
                                            Spacer()
                                            Image(systemName: client.speech.mode == mode ? "largecircle.fill.circle" : "circle")
                                                .font(.system(size: 22))
                                                .foregroundStyle(client.speech.mode == mode ? palette.accent : palette.muted)
                                                .accessibilityHidden(true)
                                        }
                                        .frame(maxWidth: .infinity, minHeight: 56).padding(.horizontal, 16).contentShape(Rectangle())
                                    }
                                    .buttonStyle(.plain)
                                    .accessibilityValue(L10n.string(client.speech.mode == mode ? "selection_selected" : "selection_not_selected"))
                                    .accessibilityIdentifier("speech-mode-\(mode.rawValue)")
                                }
                            }
                            .background(palette.card).clipShape(RoundedRectangle(cornerRadius: palette.cardRadius))
                        }
                        VStack(alignment: .leading, spacing: 12) {
                            Text(L10n.string("settings_noise_suppression"))
                            VStack(spacing: 0) {
                                ForEach(NoiseSuppressionMode.allCases, id: \.self) { mode in
                                    if mode != NoiseSuppressionMode.allCases.first {
                                        Rectangle().fill(palette.border).frame(height: 1).padding(.leading, 16)
                                    }
                                    Button {
                                        guard mode != client.noiseSuppression else { return }
                                        UISelectionFeedbackGenerator().selectionChanged()
                                        client.setNoiseSuppression(mode)
                                    } label: {
                                        HStack {
                                            Text(mode.title)
                                            Spacer()
                                            Image(systemName: client.noiseSuppression == mode ? "largecircle.fill.circle" : "circle")
                                                .font(.system(size: 22))
                                                .foregroundStyle(client.noiseSuppression == mode ? palette.accent : palette.muted)
                                                .accessibilityHidden(true)
                                        }
                                        .frame(maxWidth: .infinity, minHeight: 56)
                                        .padding(.horizontal, 16)
                                        .contentShape(Rectangle())
                                    }
                                    .buttonStyle(.plain)
                                    .accessibilityValue(L10n.string(client.noiseSuppression == mode ? "selection_selected" : "selection_not_selected"))
                                }
                            }
                            .background(palette.card)
                            .clipShape(RoundedRectangle(cornerRadius: palette.cardRadius))
                            if client.audioProcessingStatus == "switching" { Text(L10n.string("settings_audio_switching")).foregroundStyle(palette.muted) }
                            if let error = client.audioProcessingError { Text(error).font(.footnote).foregroundStyle(palette.disconnect) }
                        }
                    }.simultaneousGesture(TapGesture().onEnded { navigation.settingsSelected = false })
                    settingsEntry(.appearance, "settings_appearance", value: palette.theme.title)
                    settingsEntry(.language, "settings_language", value: L10n.string(language.selection.titleKey))
                        .accessibilityLabel(L10n.string("settings_language"))
                        .accessibilityValue(L10n.string(language.selection.titleKey))
                        .accessibilityHint(L10n.string("accessibility_choose_language"))
                    settingsEntry(.blocked, "members_blocked")
                    FileCacheSettings(client: client)
                        .simultaneousGesture(TapGesture().onEnded { navigation.settingsSelected = false })
                    settingsEntry(.about, "settings_about")
                }.padding(.horizontal, 20)
            }.padding(.top, PageTitle.inset).padding(.bottom, 20)
        }
        .simultaneousGesture(DragGesture(minimumDistance: 10).onChanged { _ in
            if split && navigation.settingsSelected { navigation.settingsSelected = false }
        }, including: split ? .all : .subviews)
        .onChange(of: settingsModal) { if $0 { navigation.settingsSelected = false } }
    }
    private func voiceDrawer(availableHeight: CGFloat, footerHeight: CGFloat) -> some View {
        let travel = Self.drawerTravel(availableHeight: availableHeight, tablet: tablet,
                                      landscape: landscape, tools: networkPanelHeight + toolCardsHeight)
        // Move the browser and its drawer together in the first resized frame.
        // Later user drags over a main-pane browser still use the normal spring.
        let transferring = (showingFiles || showingVolumes) && drawerWasSplit != split
        let expanded = transferring ? !split : navigation.drawerExpanded
        // Compact tools live inside the drawer. Render its current directory
        // as soon as the core opens it, without selecting a wide destination.
        let files = !split && client.channelFiles.open && client.channelFileTarget.map {
            $0.channel == client.currentChannel && $0.connection == navigation.connection
        } == true
        return VoiceDrawerHost(
            content: AnyView(VStack(spacing: 0) {
                VStack(spacing: 0) {
                    Color.clear.frame(height: VoiceDrawerController.headerHeight - 48)
                    voiceBar
                }
                .overlay(alignment: .top) {
                    Button {
                        if !drawerBlocksClick { setDrawerExpanded(!expanded) }
                    } label: {
                        Image(decorative: "Icon-drawer-handle").renderingMode(.template).resizable().scaledToFit()
                            .frame(width: 36, height: 3)
                            .foregroundStyle(client.connected ? palette.text : palette.muted)
                            .padding(.top, 5)
                            .frame(width: 44, height: 44, alignment: .top).contentShape(Rectangle())
                    }
                    .buttonStyle(.plain).disabled(!client.connected || travel == 0)
                    .accessibilityLabel(L10n.string(expanded && client.connected ? "voice_drawer_collapse" : "voice_drawer_expand"))
                    .accessibilityValue(L10n.string(expanded && client.connected ? "voice_drawer_expanded" : "voice_drawer_collapsed"))
                }
                DrawerNavigationHost(
                    page: !client.connected || split ? .home : navigation.userVolumesOpen ? .volumes : files ? .files : .home,
                    home: drawerPage(drawerTools),
                    detail: drawerPage(Group {
                        if !split && navigation.userVolumesOpen { UserVolumesDrawer(client: client, presentation: client.state, positions: volumePositions, short: travel < 220, onBack: { navigation.userVolumesOpen = false }) }
                        else if !split {
                            ChannelFilesDrawer(client: client, presentation: client.channelFiles,
                                               presentationError: client.channelFilesLocalError, browser: fileBrowser)
                        }
                    }),
                    // A host handoff must not animate a second, offscreen
                    // push/pop while the window and drawer resize together.
                    reduceMotion: reduceMotion || !client.connected || !expanded || transferring)
                    .frame(maxWidth: .infinity, minHeight: 0, maxHeight: .infinity, alignment: .top).clipped()
                    .accessibilityHidden(!expanded || !client.connected)
            }.frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                .foregroundStyle(palette.text).background(palette.glass ? .clear : palette.bottom)
                .environment(\.appPalette, palette)
                .environment(\.sizeCategory, sizeCategory).environment(\.locale, language.locale)
                .tint(palette.accent).ignoresSafeArea(.container)),
            glass: palette.glass, footerHeight: footerHeight, connected: client.connected,
            expanded: expanded, travel: travel, reduceMotion: reduceMotion || transferring,
            onExpanded: setDrawerExpanded, onTouch: { drawerBlocksClick = $0 })
            .padding(.horizontal, palette.glass ? 12 : 0)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
    private func drawerPage<Content: View>(_ content: Content) -> AnyView {
        AnyView(content.frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            .foregroundStyle(palette.text).background(palette.glass ? .clear : palette.bottom)
            .environment(\.appPalette, palette)
            .environment(\.sizeCategory, sizeCategory).environment(\.locale, language.locale)
            .tint(palette.accent).ignoresSafeArea(.container))
    }
    private var drawerTools: some View {
        GeometryReader { viewport in
            let networkPanel = NetworkQualityPanel(quality: client.state.networkQuality ?? NetworkQuality(),
                                                   panelWidth: viewport.size.width)
                .fixedSize(horizontal: false, vertical: true)
            Group {
                if networkPanelHeight > 0 && viewport.size.height - networkPanelHeight < 96 {
                    ScrollView {
                        VStack(spacing: 0) {
                            networkPanel
                            drawerToolCards
                        }
                    }
                } else {
                    VStack(spacing: 0) {
                        networkPanel
                        ScrollView { drawerToolCards }
                    }
                }
            }
            .onPreferenceChange(NetworkPanelHeightKey.self) { height in
                if height > 0 && abs(networkPanelHeight - height) > 0.5 { networkPanelHeight = height }
            }
        }
    }
    private var drawerToolCards: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(L10n.string("volume_tools")).font(.caption).foregroundStyle(palette.muted)
            Button {
                guard client.connected, navigation.connection == client.state.serverConnectionTarget else { return }
                if !navigation.userVolumesOpen { volumePositions = PaneScrollPositions() }
                navigation.leaveTools()
                navigation.userVolumesOpen = true
                if split { navigation.drawerExpanded = false }
            } label: {
                HStack(spacing: 14) {
                    AppIcon(name: "speaker-on", scaledSize: 26).foregroundStyle(palette.accent)
                    Text(L10n.string("volume_title")).foregroundStyle(palette.icon).frame(maxWidth: .infinity, alignment: .leading)
                    AppIcon(name: "chevron-right", size: 18).foregroundStyle(palette.muted)
                }.drawerToolCard(palette)
            }.buttonStyle(.plain).disabled(!client.connected || client.state.ownClient == nil)
            .accessibilityIdentifier("user-volumes-tool")
            Text(L10n.string("files_tools")).font(.caption).foregroundStyle(palette.muted)
            Button(action: openFiles) {
                HStack(spacing: 14) {
                    AppIcon(name: "folder", scaledSize: 26).foregroundStyle(palette.accent)
                    VStack(alignment: .leading, spacing: 4) {
                        Text(L10n.string("files_title")).foregroundStyle(palette.icon)
                        Text(L10n.string("files_subtitle")).font(.caption).foregroundStyle(palette.muted)
                    }.frame(maxWidth: .infinity, alignment: .leading)
                    AppIcon(name: "chevron-right", size: 18).foregroundStyle(palette.muted)
                }.drawerToolCard(palette)
            }.buttonStyle(.plain).disabled(!client.connected || client.state.ownClient == nil)
            .accessibilityIdentifier("channel-files-tool")
        }.padding(16).dynamicTypeSize(...DynamicTypeSize.xxxLarge)
            .background(GeometryReader { proxy in
                Color.clear.onAppear { toolCardsHeight = proxy.size.height }
                    .onChange(of: proxy.size.height) { toolCardsHeight = $0 }
            })
    }
    private func setDrawerExpanded(_ expanded: Bool) {
        guard client.connected, expanded != navigation.drawerExpanded else { return }
        UISelectionFeedbackGenerator().selectionChanged()
        navigation.drawerExpanded = expanded
        if !split && navigation.userVolumesOpen {
            if !expanded { navigation.userVolumesOpen = false }
        } else if !split {
            if expanded && client.channelFiles.open && navigation.serverEventsTarget == nil {
                navigation.filesChannel = currentChat?.conversation
            } else if !expanded {
                navigation.filesChannel = nil
            }
        }
    }
    static func drawerTravel(availableHeight: CGFloat, tablet: Bool = false, landscape: Bool = false, tools: CGFloat = 0) -> CGFloat {
        let headerHeight = VoiceDrawerController.headerHeight
        let limit = max(0, availableHeight - headerHeight)
        if landscape { return limit }
        if tablet { return min(limit, max(availableHeight / 2 - headerHeight, ceil(tools))) }
        // Reserve a usable scroll area below the header, including native container insets.
        return max(0, min(availableHeight, max(availableHeight * 7 / 10, headerHeight + 48)) - headerHeight)
    }
    static func drawerShouldExpand(height: CGFloat, travel: CGFloat, velocity: CGFloat) -> Bool {
        travel > 0 && min(travel, max(0, height)) - velocity * 0.2 > travel / 2
    }
    static func drawerOffset(_ raw: CGFloat, travel: CGFloat, limit: CGFloat = 16) -> CGFloat {
        let clamped = min(travel, max(0, raw))
        let overflow = raw - clamped
        return limit > 0 ? clamped + overflow * 0.35 / (1 + abs(overflow) * 0.35 / limit) : clamped
    }
    static func drawerRawOffset(_ offset: CGFloat, travel: CGFloat, limit: CGFloat) -> CGFloat {
        let clamped = min(travel, max(0, offset))
        let overflow = offset - clamped
        return limit > 0 ? clamped + overflow / (0.35 * (1 - min(0.999, abs(overflow) / limit))) : clamped
    }
    // Balance the visible bounds of the classic artwork against each SF Symbol.
    // Keep the asset padding everywhere else, including PTT and member badges.
    private func voiceBarIcon(_ name: String, size: CGFloat, classicScale: CGFloat) -> some View {
        AppIcon(name: name, scaledSize: size)
            .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
            .scaleEffect(palette.glass ? 1 : classicScale)
    }

    private var voiceBar: some View {
        HStack(spacing: 8) {
            HStack(spacing: 8) {
                voiceBarIcon("waveform", size: 18, classicScale: 1.21).foregroundStyle(client.connected ? palette.network(client.state.networkQuality?.iconGrade) : palette.muted)
                Text(client.connected ? L10n.format("status_connected_to_channel", client.state.channels.first { $0.id == client.currentChannel }?.name ?? "") : client.busy ? L10n.string("status_connecting") : L10n.string("status_disconnected")).font(.system(size: 12, weight: .semibold)).lineLimit(landscape ? 2 : 1)
                Spacer(minLength: 0)
            }.padding(.leading, 12).frame(maxWidth: .infinity).frame(height: 48)
            audioButtons
        }.padding(.trailing, palette.glass ? 12 : 8)
            .background(palette.glass ? .clear : palette.bottom)
            .buttonStyle(VoiceAudioButtonStyle(dragging: drawerBlocksClick, reduceMotion: reduceMotion))
    }
    private var audioButtons: some View {
        let speaking = client.connected && client.state.clients.first { $0.id == client.state.ownClient }?.speaking == true
        return HStack(spacing: 8) {
            Button {
                guard !drawerBlocksClick else { return }
                UISelectionFeedbackGenerator().selectionChanged()
                Task { await client.setAudio(input: !client.microphoneMuted) }
            } label: {
                voiceBarIcon(client.muted ? "mic-off" : "mic-on", size: 22, classicScale: client.muted ? 1.23 : 1.33)
                    .foregroundStyle(client.muted ? palette.muted : speaking ? palette.green : palette.text).frame(width: 44, height: 48).contentShape(Rectangle())
            }.accessibilityLabel(L10n.string(client.microphoneMuted ? "voice_enable_microphone" : "voice_mute")).disabled(client.audioBusy || client.deafened)
            Button {
                guard !drawerBlocksClick else { return }
                UISelectionFeedbackGenerator().selectionChanged()
                Task { await client.setAudio(output: !client.deafened) }
            } label: {
                voiceBarIcon(client.deafened ? "speaker-off" : "speaker-on", size: 22, classicScale: client.deafened ? 1.18 : 1.25)
                    .foregroundStyle(client.deafened ? palette.muted : palette.text).frame(width: 44, height: 48).contentShape(Rectangle())
            }.accessibilityLabel(L10n.string(client.deafened ? "voice_enable_listening" : "voice_disable_listening")).disabled(client.audioBusy)
        }
    }

    private func navigation(_ title: String, _ icon: String, _ index: Int) -> some View {
        Button { selectTab(index) } label: {
            VStack(spacing: 5) {
                AppIcon(name: icon, size: 22)
                    .overlay(alignment: .topTrailing) {
                        UnreadBadge(count: index == 0 ? client.channelUnreadTotal : index == 1 ? client.privateUnreadTotal : 0)
                            .offset(x: 8, y: -7)
                    }
                Text(title).font(.system(size: 12, weight: .bold))
            }
                .frame(maxWidth: .infinity).frame(minHeight: 44).foregroundStyle(navigation.tab == index ? palette.accent : palette.muted)
        }
    }
    // Delayed sheet completions and password prompts can outlive the original row.
    private func liveChannel(_ channel: Channel) -> Channel? {
        guard client.connected, navigation.connection == client.state.serverConnectionTarget else { return nil }
        return client.state.channels.first { $0.id == channel.id && $0.conversation == channel.conversation }
    }
    private func join(_ channel: Channel) {
        guard let channel = liveChannel(channel), channel.id != client.currentChannel else { return }
        if channel.password { channelPassword = ""; lockedChannel = channel } else { client.join(channel) }
    }

    private func manageChannel(_ action: ChannelManagementMenu.Action, id: UInt64, target: ServerConnectionTarget) {
        guard navigation.channelSheet.selected?.id == id, client.state.serverConnectionTarget == target,
              let channel = client.state.channels.first(where: { $0.id == id && $0.conversation == navigation.channelSheet.selected?.conversation }) else { return }
        let selection = ChannelEditSelection(channel: channel, target: target)
        switch action {
        case .createChild:
            childChannelCreation = ChannelCreation(target: target, parent: channel)
        case .edit:
            if channel.canEdit != false { editingChannel = selection }
        case .move:
            movingChannel = selection
        case .delete:
            guard channel.canDelete != false else { return }
            if channelHasMembersOrChildren(id) {
                channelDeleteError = L10n.string("error_channel_delete_not_empty")
            } else { deletingChannel = selection }
        }
    }

    private func channelHasMembersOrChildren(_ id: UInt64) -> Bool {
        client.state.clients.contains { $0.channel == id } || client.state.channels.contains { $0.parent == id }
    }

    private func deleteChannel(_ selection: ChannelEditSelection) {
        guard channelDeleteRequest == nil, selection.target == client.state.serverConnectionTarget,
              let live = liveChannel(selection.channel), live.canDelete != false else { return }
        let id = live.id
        guard !channelHasMembersOrChildren(id) else {
            channelDeleteError = L10n.string("error_channel_delete_not_empty")
            return
        }
        let request = UUID().uuidString
        do {
            try client.channelCommand("delete", target: selection.target, channel: id, request: request)
            channelDeleteRequest = request
        } catch {
            channelDeleteError = LocalizedNotice.source(of: error)?.text ?? error.localizedDescription
        }
    }
    private func showChannel(_ channel: Channel) {
        guard let channel = liveChannel(channel) else { return }
        guard !detailVisible || channelDeleteRequest == nil else { return }
        if split { navigation.browse() }
        if detailVisible {
            if navigation.channelSheet.selected?.conversation == channel.conversation {
                navigation.channelSheet.selected = nil
                return
            }
            navigation.channelSheet = ChannelSheetState()
        }
        if !navigation.channelSheet.active {
            channelMemberListHeight = 52
            channelMemberListPanning = false
        }
        navigation.channelSheet.select(channel)
    }
    static func channelSheetLayout(memberHeight: CGFloat, viewportHeight: CGFloat) -> (sheet: CGFloat, list: CGFloat) {
        let chrome: CGFloat = 172 // 44pt header + 56pt action + padding and spacing.
        let maximum = max(chrome + 52, viewportHeight * 0.78)
        let list = min(max(52, memberHeight), maximum - chrome)
        return (chrome + list, list)
    }
}

struct ChannelManagementMenu: UIViewRepresentable {
    @Environment(\.appPalette) private var palette
    enum Action: Equatable { case createChild, edit, move, delete }

    struct Items: Equatable {
        let target: ServerConnectionTarget
        let channelID: UInt64
        let canEdit: Bool
        let canDelete: Bool
        let language: AppLanguage
    }

    let items: Items
    let onAction: (Action) -> Void
    @ScaledMetric private var iconSize: CGFloat = 24

    func makeCoordinator() -> Coordinator { Coordinator() }

    func makeUIView(context: Context) -> UIButton {
        let button = UIButton(type: .system)
        button.showsMenuAsPrimaryAction = true
        return button
    }

    func updateUIView(_ button: UIButton, context: Context) {
        button.tintColor = UIColor(palette.accent)
        context.coordinator.update(button, items: items, iconSize: iconSize, palette: palette, onAction: onAction)
    }

    @MainActor final class Coordinator {
        private var displayed: Items?
        private var displayedIconSize: CGFloat?
        private var colors: AppPalette?
        private var onAction: ((Action) -> Void)?

        func update(_ button: UIButton, items: Items, iconSize: CGFloat, palette: AppPalette = Palette, onAction: @escaping (Action) -> Void) {
            self.onAction = onAction
            if displayedIconSize != iconSize || colors?.glass != palette.glass {
                button.setImage(AppIcon.moreButtonImage(size: iconSize, palette: palette), for: .normal)
                displayedIconSize = iconSize
            }

            // Reassigning the system menu while it is visible can animate its rows again.
            guard displayed != items || colors != palette else { return }
            colors = palette
            displayed = items
            button.accessibilityLabel = L10n.string("channel_manage")
            func action(_ kind: Action, _ title: String, _ icon: String, destructive: Bool = false) -> UIAction {
                AppMenu.action(L10n.string(title), icon: icon, destructive: destructive,
                               palette: palette, tint: destructive ? palette.menuDestructive : nil) { [weak self] in
                    if let self, self.displayed == items {
                        self.onAction?(kind)
                    }
                }
            }
            var actions = [action(.createChild, "channel_create_child", "plus")]
            if items.canEdit { actions.append(action(.edit, "channel_edit_title", "pencil")) }
            actions.append(action(.move, "channel_move_title", "sort"))
            if items.canDelete { actions.append(action(.delete, "channel_delete_title", "trash", destructive: true)) }
            button.menu = UIMenu(children: actions)
        }
    }
}

struct ChannelEditSelection: Identifiable {
    let channel: Channel
    let target: ServerConnectionTarget
    var id: UInt64 { channel.id }
}

struct ChannelCreation: Identifiable {
    let target: ServerConnectionTarget
    let parent: Channel?
    let id = UUID()
}

private struct ChannelFormChoice: View {
    @Environment(\.appPalette) private var palette
    let title: String
    let prefix: String
    @Binding var selection: String
    let options: [String]

    var body: some View {
        let label = ChannelFormChoiceMenu.Label(title: L10n.string(title), value: L10n.string(prefix + selection), palette: palette)
        label.hidden().overlay {
            ChannelFormChoiceMenu(label: label, selection: selection,
                options: options.map { .init(value: $0, title: L10n.string(prefix + $0)) }) { selection = $0 }
                .frame(minHeight: 44)
        }
    }
}

struct ChannelFormChoiceMenu: UIViewControllerRepresentable {
    struct Label: View, Equatable {
        let title: String
        let value: String
        var palette = Palette

        var body: some View {
            HStack(spacing: 6) {
                Text(title).foregroundStyle(palette.text)
                Spacer(minLength: 12)
                Text(value).multilineTextAlignment(.trailing)
                AppIcon(name: "chevrons-up-down", size: 14)
                    .environment(\.appPalette, palette)
            }.foregroundStyle(palette.accent).frame(minHeight: 22)
        }
    }

    struct Option: Equatable {
        let value: String
        let title: String
    }

    let label: Label
    let selection: String
    let options: [Option]
    let onSelect: (String) -> Void

    func makeUIViewController(context: Context) -> Controller { Controller(label: label) }

    func updateUIViewController(_ controller: Controller, context: Context) {
        controller.update(label: label, selection: selection, options: options,
                          enabled: context.environment.isEnabled, onSelect: onSelect)
    }

    final class Controller: UIViewController {
        let button = UIButton(type: .system)
        private let labelHost: UIHostingController<Label>
        private var selection: String?
        private var options: [Option] = []
        private var onSelect: ((String) -> Void)?
        private static let checkmark = UIImage(named: "Icon-checkmark").map { source in
            let size = CGSize(width: 18, height: 18)
            return UIGraphicsImageRenderer(size: size).image { _ in
                source.withRenderingMode(.alwaysOriginal).draw(in: CGRect(origin: .zero, size: size))
            }
        }

        init(label: Label) {
            labelHost = UIHostingController(rootView: label)
            super.init(nibName: nil, bundle: nil)
        }

        required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

        override func loadView() {
            view = button
            button.showsMenuAsPrimaryAction = true
            if #available(iOS 16.0, *) { button.preferredMenuElementOrder = .fixed }
            button.isAccessibilityElement = true

            addChild(labelHost)
            let content = labelHost.view!
            content.frame = button.bounds
            content.autoresizingMask = [.flexibleWidth, .flexibleHeight]
            content.backgroundColor = .clear
            content.isUserInteractionEnabled = false
            content.accessibilityElementsHidden = true
            button.addSubview(content)
            labelHost.didMove(toParent: self)
            button.configurationUpdateHandler = { [weak content] button in
                content?.alpha = button.isEnabled ? (button.isHighlighted ? 0.75 : 1) : 0.5
            }
        }

        func update(label: Label, selection: String, options: [Option], enabled: Bool, onSelect: @escaping (String) -> Void) {
            loadViewIfNeeded()
            self.onSelect = onSelect
            if button.isEnabled != enabled { button.isEnabled = enabled }
            let colorsChanged = labelHost.rootView.palette != label.palette
            if labelHost.rootView != label || button.accessibilityLabel == nil {
                labelHost.rootView = label
                button.accessibilityLabel = label.title
                button.accessibilityValue = label.value
            }

            // Keep the visible native actions through unrelated Client updates.
            guard colorsChanged || self.selection != selection || self.options != options else { return }
            self.selection = selection
            self.options = options
            button.menu = UIMenu(children: options.map { option in
                let selected = option.value == selection
                let image = label.palette.glass ? nil : Self.checkmark?.withTintColor(
                    selected ? UIColor(label.palette.text) : .clear, renderingMode: .alwaysOriginal)
                return UIAction(title: option.title, image: image, state: label.palette.glass && selected ? .on : .off) { [weak self] _ in
                    guard let self, self.button.isEnabled, self.options == options, self.selection == selection else { return }
                    self.onSelect?(option.value)
                }
            })
            // UIKit can copy menu elements when installing them on a button.
            for (option, action) in zip(options, button.menu?.children ?? []) where option.value == selection {
                action.accessibilityTraits.insert(.selected)
            }
        }
    }
}

// Configure the existing sheet so rotation keeps the form, focus and dismissal state.
private struct PhoneFormPresentation: UIViewControllerRepresentable {
    final class Anchor: UIViewController {
        private let maximumWidth: CGFloat = 580
        private weak var formHost: UIViewController?

        override func viewWillLayoutSubviews() {
            super.viewWillLayoutSubviews()
            // SwiftUI can restore its form width when rotating back from portrait.
            if traitCollection.verticalSizeClass == .compact, let host = formHost,
               host.preferredContentSize.width != maximumWidth {
                host.preferredContentSize.width = maximumWidth
            }
        }

        override func willMove(toParent parent: UIViewController?) {
            super.willMove(toParent: parent)
            guard var host = parent else { return }
            while let ancestor = host.parent { host = ancestor }
            guard let sheet = host.sheetPresentationController else { return }
            formHost = host
            sheet.prefersEdgeAttachedInCompactHeight = true
            sheet.widthFollowsPreferredContentSizeWhenEdgeAttached = true
            host.preferredContentSize.width = maximumWidth
        }
    }

    func makeUIViewController(context: Context) -> Anchor { Anchor() }
    func updateUIViewController(_ controller: Anchor, context: Context) {}
}

// Form sheets share native navigation, grouped surfaces and one final action.
struct AppSheet<Content: View>: View {
    @Environment(\.appPalette) private var palette
    let title: String
    var saving = false
    var closeLabel = "action_cancel"
    let onClose: () -> Void
    @ViewBuilder let content: () -> Content

    var body: some View {
        NavigationView {
            content()
                .navigationTitle(L10n.string(title))
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button(L10n.string(closeLabel), action: onClose).disabled(saving)
                    }
                }
        }
        .navigationViewStyle(.stack)
        .background {
            if UIDevice.current.userInterfaceIdiom == .phone { PhoneFormPresentation() }
        }
        .appFormSize()
        .tint(palette.accent)
        .interactiveDismissDisabled(saving)
    }
}

struct AppFormAction: View {
    let title: String
    var enabled = true
    var saving = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            if saving { ProgressView().accessibilityLabel(L10n.string(title)) }
            else { Text(L10n.string(title)) }
        }
        .disabled(saving || !enabled)
    }
}

struct ChannelCreateView: View {
    @Environment(\.appPalette) private var palette
    @Environment(\.dismiss) private var dismiss
    @ObservedObject var client: Client
    let selection: ChannelCreation
    let onCreated: (UInt64) -> Void
    @State private var name = ""
    @State private var password = ""
    @State private var type = "temporary"
    @State private var position = "bottom"
    @State private var request: String?
    @State private var error: String?

    private var nameValid: Bool { !name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }

    var body: some View {
        AppSheet(title: selection.parent == nil ? "channel_create_title" : "channel_create_child", saving: request != nil, onClose: { dismiss() }) {
            Form {
                Section {
                    TextField(L10n.string("channel_edit_name"), text: $name)
                        .accessibilityLabel(L10n.string("channel_edit_name"))
                    SecureField(L10n.string("channel_password"), text: $password)
                        .textContentType(.oneTimeCode).autocorrectionDisabled()
                    ChannelFormChoice(title: "channel_edit_type", prefix: "channel_edit_", selection: $type,
                                      options: ["temporary", "semi_permanent", "permanent"])
                    if selection.parent == nil {
                        ChannelFormChoice(title: "channel_position", prefix: "channel_position_", selection: $position,
                                          options: ["top", "bottom"])
                    }
                } header: {
                    if let parent = selection.parent { Text(L10n.format("channel_create_under", parent.name)) }
                }.disabled(request != nil)
                Section {
                    if let error { Text(error).foregroundStyle(palette.disconnect) }
                    AppFormAction(title: "channel_create_action", enabled: nameValid, saving: request != nil, action: save)
                }
            }
        }
        .onChange(of: client.channelCommandResults["create"]) { result in
            guard let result, result.requestId == request else { return }
            request = nil
            if let id = result.channel, result.error == nil { onCreated(id) }
            else { error = L10n.coreError(result.error ?? "channel_create_failed", detail: result.detail) }
        }
    }

    private func save() {
        guard request == nil, nameValid else { return }
        if let parent = selection.parent,
           !client.state.channels.contains(where: { $0.id == parent.id && $0.conversation == parent.conversation }) { return }
        var changes = ["name": name, "password": password, "channel_type": type]
        if selection.parent == nil { changes["position"] = position }
        let id = UUID().uuidString
        do {
            try client.channelCommand("create", target: selection.target, channel: selection.parent?.id ?? 0,
                                      request: id, changes: changes)
            request = id; error = nil
        } catch {
            self.error = LocalizedNotice.source(of: error)?.text ?? error.localizedDescription
        }
    }
}

struct ChannelMoveView: View {
    @Environment(\.appPalette) private var palette
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @ObservedObject var client: Client
    let selection: ChannelEditSelection
    @State private var original: Channel
    @State private var parent: UInt64
    @State private var siblings: [Channel]
    @State private var preview: [Channel]
    @State private var rowFrames: [UInt64: CGRect] = [:]
    @GestureState private var gestureActive = false
    @State private var drag: ChannelMoveDrag?
    @State private var choosingParent = false
    @State private var request: String?
    @State private var error: String?

    init(client: Client, selection: ChannelEditSelection) {
        self.client = client; self.selection = selection
        let original = selection.channel
        let rows = client.orderedChannels.map(\.channel).filter { $0.parent == original.parent }
        _original = State(initialValue: original)
        _parent = State(initialValue: original.parent)
        _siblings = State(initialValue: rows.filter { $0.id != original.id })
        _preview = State(initialValue: rows)
    }

    private var index: Int? { preview.firstIndex { $0.id == original.id } }
    private var order: UInt64 {
        guard let index, index > 0 else { return 0 }
        return preview[index - 1].id
    }
    private var canSave: Bool {
        request == nil && drag == nil && index != nil && (parent != original.parent || order != original.order)
    }
    private var reorderAnimation: Animation? {
        reduceMotion ? nil : .timingCurve(0, 0, 0.2, 1, duration: 0.18)
    }
    private var forbiddenParents: Set<UInt64> {
        let descendants = Dictionary(grouping: client.state.channels, by: \.parent)
        var visited: Set<UInt64> = []
        var pending = [original.id]
        while let channel = pending.popLast() {
            if visited.insert(channel).inserted { pending.append(contentsOf: (descendants[channel] ?? []).map(\.id)) }
        }
        return visited
    }

    var body: some View {
        AppSheet(title: choosingParent ? "channel_choose_parent" : "channel_move_title", saving: request != nil, onClose: {
            if choosingParent { choosingParent = false } else { dismiss() }
        }) {
            Group {
                if choosingParent {
                    List {
                        parentEntry(id: 0, name: L10n.string("channel_root_level"), depth: 0)
                        let excluded = forbiddenParents
                        ForEach(client.orderedChannels, id: \.channel.id) { entry in
                            if !excluded.contains(entry.channel.id), entry.channel.spacer == nil {
                                parentEntry(id: entry.channel.id, name: entry.channel.name, depth: entry.depth)
                            }
                        }
                    }
                } else {
                    ScrollViewReader { reader in
                        ScrollView {
                            VStack(alignment: .leading, spacing: 0) {
                                moveTarget
                                Text(L10n.string("channel_move_drag"))
                                    .font(.callout.weight(.semibold))
                                    .foregroundStyle(palette.muted)
                                    .padding(.horizontal, 16)
                                    .padding(.vertical, 24)
                                    .accessibilityAddTraits(.isHeader)
                                LazyVStack(spacing: 30) {
                                    ForEach(preview) { row in
                                        positionedRow(row)
                                    }
                                }
                                .padding(.horizontal, 16)
                            }
                            .padding(.horizontal, 16)
                            .padding(.top, 32)
                            .padding(.bottom, 16)
                        }
                            .background(Color(uiColor: .systemGroupedBackground))
                            .overlay { dragOverlay(reader) }
                            .onPreferenceChange(ChannelMoveFrames.self) { rowFrames = $0 }
                            .onChange(of: gestureActive) { active in
                                if !active, let startingRows = drag?.startingRows {
                                    withAnimation(reorderAnimation) { preview = startingRows }
                                    drag = nil
                                }
                            }
                            .safeAreaInset(edge: .bottom, spacing: 0) { saveBar }
                            .task(id: parent) {
                                guard index != nil else { return }
                                await Task.yield()
                                guard !Task.isCancelled else { return }
                                reader.scrollTo(original.id)
                            }
                    }
                }
            }
        }
        .onChange(of: client.channelCommandResults["move"]) { result in
            guard let result, result.requestId == request else { return }
            request = nil
            if let code = result.error {
                error = L10n.coreError(code, detail: result.detail)
                if code == "channel_position_changed", let latest = client.state.channels.first(where: { $0.id == original.id }) {
                    original = latest
                    setParent(client.state.channels.contains { $0.id == parent } || parent == 0 ? parent : latest.parent)
                }
            } else { dismiss() }
        }
    }

    private var moveTarget: some View {
        Button { choosingParent = true } label: {
            HStack {
                Text(L10n.string("channel_move_target")).foregroundStyle(palette.text)
                Spacer()
                Text(parent == 0 ? L10n.string("channel_as_root") :
                    L10n.format("channel_as_child", client.state.channels.first { $0.id == parent }?.name ?? ""))
                    .multilineTextAlignment(.trailing)
                AppIcon(name: "chevron-right", scaledSize: 14).accessibilityHidden(true)
            }.foregroundStyle(palette.accent)
                .padding(.horizontal, 16)
                .padding(.vertical, 10)
                .frame(minHeight: 72)
                .background(Color(uiColor: .secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 24))
        }.buttonStyle(.plain)
            .disabled(request != nil || drag != nil)
            .accessibilityIdentifier("channel-move-target")
    }

    @ViewBuilder private func positionedRow(_ row: Channel) -> some View {
        let selected = row.id == original.id
        let card = moveRow(row)
            .opacity(selected && drag != nil ? 0 : 1)
            .background {
                GeometryReader { geometry in
                    Color.clear.preference(key: ChannelMoveFrames.self,
                        value: [row.id: geometry.frame(in: .global)])
                }
            }
        if selected && request == nil && drag == nil {
            card.accessibilityElement(children: .combine)
                .accessibilityAction(named: Text(L10n.string("channel_move_up"))) {
                    if let index, index > 0 { move(preview[index - 1].id, after: false) }
                }
                .accessibilityAction(named: Text(L10n.string("channel_move_down"))) {
                    if let index, index + 1 < preview.count { move(preview[index + 1].id, after: true) }
                }
        } else { card }
    }

    private func moveRow(_ row: Channel) -> some View {
        let selected = row.id == original.id
        return HStack(spacing: 0) {
            HStack(spacing: 10) {
                ChannelIcon(channel: row)
                Text(row.spacer.flatMap { $0.text.isEmpty ? nil : $0.text } ?? row.name)
                    .foregroundStyle(palette.text)
                    .lineLimit(2)
                Spacer(minLength: 0)
            }.padding(.horizontal, 12).frame(minHeight: 48)
                .background(selected ? palette.selected : palette.card)
                .clipShape(RoundedRectangle(cornerRadius: palette.cardRadius))
                .overlay(RoundedRectangle(cornerRadius: palette.cardRadius).strokeBorder(selected ? palette.accent : palette.border))
            if selected && request == nil {
                AppIcon(name: "channel-reorder-handle", size: 22)
                    .foregroundStyle(palette.original ? Color(hex: 0x49494B) : palette.muted)
                    .frame(width: 32)
                    .accessibilityHidden(true)
            }
        }
    }

    private func dragOverlay(_ reader: ScrollViewProxy) -> some View {
        GeometryReader { geometry in
            let bounds = geometry.frame(in: .global)
            if let frame = drag?.frame ?? rowFrames[original.id], request == nil, drag != nil || frame.intersects(bounds) {
                if let drag {
                    moveRow(original).frame(width: frame.width, height: frame.height)
                        .position(x: frame.midX - bounds.minX, y: drag.centerY - bounds.minY)
                        .transaction { $0.animation = nil }
                        .allowsHitTesting(false)
                        .accessibilityHidden(true)
                }
                // Keep the gesture attached to the viewport when the source row scrolls offscreen.
                Color.clear.contentShape(Rectangle()).frame(width: 44, height: frame.height)
                    .position(x: frame.maxX - 22 - bounds.minX, y: frame.midY - bounds.minY)
                    .gesture(DragGesture(minimumDistance: 4, coordinateSpace: .global)
                        .updating($gestureActive) { _, active, _ in active = true }
                        .onChanged { value in
                            var current = drag ?? ChannelMoveDrag(frame: frame, startingRows: preview)
                            current.translation = value.translation.height
                            drag = current
                            place(at: current.centerY, within: bounds)
                        }
                        .onEnded { value in
                            if let drag { place(at: drag.frame.midY + value.translation.height, within: bounds) }
                            drag = nil
                        })
                    .accessibilityHidden(true)
                    .task(id: drag != nil) {
                        while let drag, !Task.isCancelled {
                            let rows = visibleRows(in: bounds)
                            let scroll = edgeScroll(at: drag.centerY - bounds.minY, height: bounds.height,
                                                    first: rows.first?.id, last: rows.last?.id)
                            if let scroll {
                                withAnimation(reduceMotion ? nil : .linear(duration: 0.16)) {
                                    reader.scrollTo(scroll.id, anchor: scroll.down ? .bottom : .top)
                                }
                            }
                            try? await Task.sleep(nanoseconds: 180_000_000)
                            if scroll != nil, !Task.isCancelled, let current = self.drag {
                                place(at: current.centerY, within: bounds)
                            }
                        }
                    }
            }
        }.clipped()
    }

    private func visibleRows(in bounds: CGRect) -> [(id: UInt64, frame: CGRect)] {
        preview.compactMap { row in
            guard let frame = rowFrames[row.id], frame.intersects(bounds) else { return nil }
            return (row.id, frame)
        }
    }

    private func place(at y: CGFloat, within bounds: CGRect) {
        guard y >= bounds.minY, y <= bounds.maxY else { return }
        let siblings = visibleRows(in: bounds).filter { $0.id != original.id }
        if let next = siblings.first(where: { y < $0.frame.midY }) {
            move(next.id, after: false)
        } else if let last = siblings.last {
            move(last.id, after: true)
        }
    }

    private func edgeScroll(at y: CGFloat, height: CGFloat, first: UInt64?, last: UInt64?) -> (id: UInt64, down: Bool)? {
        if y >= 0, y < 50, let first, let index = preview.firstIndex(where: { $0.id == first }), index > 0 {
            return (preview[index - 1].id, false)
        }
        if y <= height, y > height - 50, let last, let index = preview.firstIndex(where: { $0.id == last }), index + 1 < preview.count {
            return (preview[index + 1].id, true)
        }
        return nil
    }

    private func move(_ sibling: UInt64, after: Bool) {
        guard request == nil, let index, let target = preview.firstIndex(where: { $0.id == sibling }) else { return }
        let insertion = target + (after ? 1 : 0)
        guard insertion != index, insertion != index + 1 else { return }
        withAnimation(reorderAnimation) {
            preview.move(fromOffsets: IndexSet(integer: index), toOffset: insertion)
        }
    }

    private var saveBar: some View {
        VStack(alignment: .leading, spacing: 10) {
            if let error { Text(error).foregroundStyle(palette.disconnect) }
            AppFormAction(title: "channel_move_save", enabled: canSave, saving: request != nil, action: save)
                .buttonStyle(ChannelMoveSaveStyle())
        }.padding(.horizontal, 16).padding(.vertical, 8)
            .background(Color(uiColor: .systemGroupedBackground))
    }

    private func parentEntry(id: UInt64, name: String, depth: Int) -> some View {
        Button { setParent(id); choosingParent = false } label: {
            HStack {
                Text(name).foregroundStyle(palette.text)
                Spacer()
                if id == parent { AppIcon(name: "checkmark", scaledSize: 18).accessibilityHidden(true) }
            }.padding(.leading, CGFloat(min(depth, 4)) * 10).frame(minHeight: 40)
        }.accessibilityAddTraits(id == parent ? .isSelected : [])
            .accessibilityIdentifier("channel-parent-\(id)")
    }

    private func setParent(_ id: UInt64) {
        if id == parent, !preview.isEmpty, choosingParent { return }
        parent = id
        let rows = client.orderedChannels.map(\.channel).filter { $0.parent == id }
        siblings = rows.filter { $0.id != original.id }
        preview = id == original.parent ? rows : siblings + [original]
    }

    private func save() {
        guard canSave, client.state.channels.contains(where: {
            $0.id == original.id && $0.conversation == original.conversation
        }) else { return }
        let id = UUID().uuidString
        let changes: [String: Any] = [
            "parent": parent, "order": order, "original_parent": original.parent, "original_order": original.order,
            "siblings": siblings.map { ["id": $0.id, "order": $0.order] },
        ]
        do {
            try client.channelCommand("move", target: selection.target, channel: original.id, request: id, changes: changes)
            request = id; error = nil
        } catch {
            self.error = LocalizedNotice.source(of: error)?.text ?? error.localizedDescription
        }
    }
}

private struct ChannelMoveFrames: PreferenceKey {
    static let defaultValue: [UInt64: CGRect] = [:]
    static func reduce(value: inout [UInt64: CGRect], nextValue: () -> [UInt64: CGRect]) {
        value.merge(nextValue(), uniquingKeysWith: { _, newest in newest })
    }
}

private struct ChannelMoveDrag {
    let frame: CGRect
    let startingRows: [Channel]
    var translation: CGFloat = 0
    var centerY: CGFloat { frame.midY + translation }
}

private struct ChannelMoveSaveStyle: ButtonStyle {
    @Environment(\.appPalette) private var palette
    @Environment(\.isEnabled) private var enabled
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func makeBody(configuration: Configuration) -> some View {
        let recovery = Animation.timingCurve(0, 0, 0.2, 1, duration: 0.35)
        configuration.label.font(.body).foregroundStyle(enabled ? palette.accent : Color(uiColor: .tertiaryLabel))
            .padding(.horizontal, 16).frame(maxWidth: .infinity, minHeight: 52, alignment: .leading)
            .background(Color(uiColor: .secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 26))
            .contentShape(Rectangle())
            .opacity(configuration.isPressed ? 0.75 : 1)
            .animation(configuration.isPressed || reduceMotion ? nil : recovery, value: configuration.isPressed)
    }
}

struct ChannelEditView: View {
    @Environment(\.appPalette) private var palette
    @Environment(\.dismiss) private var dismiss
    @ObservedObject var client: Client
    let selection: ChannelEditSelection
    @State private var name: String
    @State private var topic: String
    @State private var description: String
    @State private var originalDescription: String?
    @State private var passwordMode = "keep"
    @State private var password = ""
    @State private var limitMode: String
    @State private var limit: String
    @State private var type: String
    @State private var request: String?
    @State private var error: String?

    init(client: Client, selection: ChannelEditSelection) {
        self.client = client
        self.selection = selection
        let channel = selection.channel
        _name = State(initialValue: channel.name)
        _topic = State(initialValue: channel.topic ?? "")
        _description = State(initialValue: channel.description ?? "")
        _originalDescription = State(initialValue: channel.description)
        _limitMode = State(initialValue: channel.maxClients?.mode ?? "unknown")
        _limit = State(initialValue: channel.maxClients?.value.map(String.init) ?? "")
        _type = State(initialValue: channel.channelType ?? "unknown")
    }

    private var latestDescription: String? {
        client.state.channels.first { $0.id == selection.channel.id }?.description
    }

    private var changes: [String: Any] {
        let channel = selection.channel
        var values: [String: Any] = [:]
        if name != channel.name { values["name"] = name }
        if topic != (channel.topic ?? "") { values["topic"] = topic }
        if let originalDescription, description != originalDescription { values["description"] = description }
        if passwordMode == "set" { values["password"] = ["mode": "set", "value": password] }
        if passwordMode == "remove" { values["password"] = ["mode": "remove"] }
        if limitMode == "unlimited", channel.maxClients?.mode != "unlimited" {
            values["max_clients"] = ["mode": "unlimited"]
        }
        if limitMode == "limited", let count = UInt16(limit),
           channel.maxClients?.mode != "limited" || Int(count) != channel.maxClients?.value {
            values["max_clients"] = ["mode": "limited", "value": count] as [String: Any]
        }
        if type != "unknown", type != channel.channelType { values["channel_type"] = type }
        return values
    }

    private var valid: Bool {
        !name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
            && (limitMode != "limited" || UInt16(limit) != nil)
            && (passwordMode != "set" || !password.isEmpty)
    }

    var body: some View {
        AppSheet(title: "channel_edit_title", saving: request != nil, onClose: { dismiss() }) {
            Form {
                Section(selection.channel.name) {
                    field("channel_edit_name") {
                        TextField("", text: $name).accessibilityLabel(L10n.string("channel_edit_name"))
                    }
                    field("channel_edit_topic") {
                        TextField("", text: $topic).accessibilityLabel(L10n.string("channel_edit_topic"))
                    }
                    field("channel_edit_description") {
                        if originalDescription != nil {
                            TextEditor(text: $description)
                                .frame(minHeight: 96)
                                .accessibilityLabel(L10n.string("channel_edit_description"))
                        } else if client.channelCommandResults["description"]?.error != nil {
                            Text(L10n.string("error_channel_description_failed")).font(.footnote).foregroundStyle(palette.muted)
                        } else {
                            ProgressView()
                        }
                    }
                }.disabled(request != nil)
                Section {
                    ChannelFormChoice(title: "channel_password", prefix: "channel_edit_password_", selection: $passwordMode,
                                      options: ["keep", "set", "remove"])
                    if passwordMode == "set" {
                        SecureField(L10n.string("channel_edit_password_set"), text: $password)
                            .textContentType(.oneTimeCode).autocorrectionDisabled()
                    }
                    ChannelFormChoice(title: "channel_edit_max_clients", prefix: "channel_edit_", selection: $limitMode,
                                      options: (selection.channel.maxClients == nil ? ["unknown"] : []) + ["unlimited", "limited"])
                    if limitMode == "limited" {
                        TextField(L10n.string("channel_edit_max_clients"), text: $limit).keyboardType(.numberPad)
                    }
                    ChannelFormChoice(title: "channel_edit_type", prefix: "channel_edit_", selection: $type,
                                      options: (selection.channel.channelType == nil ? ["unknown"] : []) + ["temporary", "semi_permanent", "permanent"])
                }.disabled(request != nil)
                Section {
                    if let error { Text(error).foregroundStyle(palette.disconnect) }
                    AppFormAction(title: "action_save", enabled: valid && !changes.isEmpty, saving: request != nil, action: save)
                }
            }
        }
        .onChange(of: passwordMode) { if $0 != "set" { password = "" } }
        .onAppear { loadDescription(latestDescription) }
        .onChange(of: latestDescription, perform: loadDescription)
        .onChange(of: client.channelCommandResults["edit"]) { result in
            guard let result, result.requestId == request else { return }
            request = nil
            if let code = result.error { error = L10n.coreError(code, detail: result.detail) }
            else { dismiss() }
        }
    }

    private func field<Content: View>(_ label: String, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(L10n.string(label)).font(.subheadline).foregroundStyle(palette.muted)
            content()
        }
    }

    private func loadDescription(_ value: String?) {
        guard originalDescription == nil, let value else { return }
        originalDescription = value; description = value
    }

    private func save() {
        guard request == nil, valid, !changes.isEmpty, client.state.channels.contains(where: {
            $0.id == selection.channel.id && $0.conversation == selection.channel.conversation && $0.canEdit != false
        }) else { return }
        let id = UUID().uuidString
        do {
            try client.channelCommand("edit", target: selection.target, channel: selection.channel.id,
                                      request: id, changes: changes)
            error = nil; request = id
        } catch {
            self.error = LocalizedNotice.source(of: error)?.text ?? error.localizedDescription
        }
    }
}

struct PrivateChatView: View {
    @ObservedObject var client: Client
    let member: Member
    var body: some View {
        ChatView(client: client, title: member.name, conversation: member.conversation ?? "", member: member)
    }
}

struct ChannelChatView: View {
    @ObservedObject var client: Client
    let channel: Channel
    var body: some View {
        ChatView(client: client, title: channel.name, conversation: channel.conversation, channel: channel)
    }
}

struct ServerEventsView: View {
    @Environment(\.appPalette) private var palette
    @ObservedObject var client: Client
    let target: ServerConnectionTarget
    var embedded = false
    var positions = PaneScrollPositions()
    @State private var visibilityToken = UUID()

    private var visible: Bool { client.state.serverConnectionTarget == target }

    var body: some View {
        Group {
            if embedded { events }
            else {
                events.navigationBarHidden(false)
                    .navigationBarTitleDisplayMode(.inline)
                    .navigationTitle(L10n.string("server_events_title"))
            }
        }
        .onAppear { if visible { updateVisibility(true) } }
        .onChange(of: visible) { updateVisibility($0) }
        .onDisappear { updateVisibility(false) }
    }

    private var events: some View {
        let entries = client.serverEventLog.serverId == target.serverId ? client.serverEventLog.entries : []
        return VStack(spacing: 0) {
            if !visible {
                Text(L10n.string(client.reconnecting ? "status_reconnecting" : "status_disconnected"))
                    .font(.caption).foregroundStyle(palette.muted)
                    .padding(.horizontal, 14).padding(.vertical, 8)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(palette.card, ignoresSafeAreaEdges: [])
            }
            if entries.isEmpty {
                Text(L10n.string("server_events_empty"))
                    .font(.body).foregroundStyle(palette.muted).multilineTextAlignment(.center)
                    .padding(24).frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 12) {
                        ForEach(entries) { entry in
                            VStack(alignment: .leading, spacing: 4) {
                                Text(Date(timeIntervalSince1970: Double(entry.timestamp) / 1000)
                                    .formatted(.dateTime.year(.twoDigits).month(.defaultDigits).day().hour().minute().second().locale(L10n.locale)))
                                    .font(.caption).foregroundStyle(palette.muted)
                                Text(entry.body).font(.body).textSelection(.enabled)
                            }
                            .frame(maxWidth: .infinity, alignment: .leading)
                        }
                    }.padding(14)
                        .background {
                            PaneScrollAnchor(positions: positions, key: target.eventsVisibility)
                                .allowsHitTesting(false).accessibilityHidden(true)
                        }
                }
            }
        }
        .foregroundStyle(palette.text)
        .background(palette.background.ignoresSafeArea())
    }

    private func updateVisibility(_ visible: Bool) {
        client.setChatVisible(server: target.serverId, conversation: target.eventsVisibility, token: visibilityToken,
                              visible: visible, connectionId: target.connectionId)
    }
}

// Keep press feedback local to opacity. A spring on the label can lag behind
// the composer when the panel changes height as the finger lifts.
private struct ChatActionsButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label.opacity(configuration.isPressed ? 0.25 : 1)
    }
}

// Only the drawer needs per-frame layout. Keep the composer outside its animation.
private struct ChatMotionProgress<Content: View>: View, Animatable {
    var animatableData: CGFloat
    let content: (CGFloat) -> Content

    var body: some View { content(animatableData) }
}

private struct ChatControlsHeightKey: PreferenceKey {
    static let defaultValue: CGFloat = 0
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = max(value, nextValue()) }
}

private struct ChatActionsHeightKey: PreferenceKey {
    static let defaultValue: CGFloat = 0
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = max(value, nextValue()) }
}

// Full-strength material merges adjacent lines into a flat patch. Hold the
// system blur at a low intensity, independent of the panel's slide progress.
private struct ChatActionsBlur: UIViewRepresentable {
    func makeUIView(context: Context) -> UIVisualEffectView {
        let view = UIVisualEffectView()
        view.isUserInteractionEnabled = false
        context.coordinator.addAnimations { [weak view] in
            view?.effect = UIBlurEffect(style: .systemUltraThinMaterial)
        }
        context.coordinator.fractionComplete = 0.16
        return view
    }

    func makeCoordinator() -> UIViewPropertyAnimator {
        UIViewPropertyAnimator(duration: 1, curve: .linear)
    }

    func updateUIView(_ view: UIVisualEffectView, context: Context) {}

    static func dismantleUIView(_ view: UIVisualEffectView, coordinator: UIViewPropertyAnimator) {
        coordinator.stopAnimation(true)
    }
}

// NavigationView can veto a pop when the system bar is hidden. Keep the
// system recognizers and transitions, scoped to the visible private chat.
@available(iOS 26, *)
private struct ChatPopGestures: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> Controller { Controller() }
    func updateUIViewController(_ controller: Controller, context: Context) {}
    static func dismantleUIViewController(_ controller: Controller, coordinator: ()) { controller.restore() }

    final class Controller: UIViewController, UIGestureRecognizerDelegate {
        private var saved: [(UIGestureRecognizer, UIGestureRecognizerDelegate?)] = []
        private weak var page: UIViewController?

        override func viewDidAppear(_ animated: Bool) {
            super.viewDidAppear(animated)
            guard saved.isEmpty, let nav = navigationController, nav.viewControllers.count > 1,
                  let top = nav.topViewController, view.isDescendant(of: top.view) else { return }
            page = top
            for case let gesture? in [nav.interactivePopGestureRecognizer, nav.interactiveContentPopGestureRecognizer] {
                saved.append((gesture, gesture.delegate))
                gesture.delegate = self
            }
        }

        override func viewDidDisappear(_ animated: Bool) {
            super.viewDidDisappear(animated)
            restore()
        }

        func restore() {
            for (gesture, original) in saved where gesture.delegate === self {
                gesture.delegate = original
            }
            saved.removeAll()
            page = nil
        }

        func gestureRecognizerShouldBegin(_ gesture: UIGestureRecognizer) -> Bool {
            guard let nav = navigationController, let page, nav.topViewController === page,
                  nav.viewControllers.count > 1, nav.transitionCoordinator == nil,
                  nav.presentedViewController == nil else { return false }
            if let pan = gesture as? UIPanGestureRecognizer {
                let velocity = pan.velocity(in: nav.view)
                return (nav.view.effectiveUserInterfaceLayoutDirection == .rightToLeft ? -velocity.x : velocity.x) > abs(velocity.y)
            }
            return true
        }
    }
}

private extension ChatMessage {
    var date: Date { Date(timeIntervalSince1970: Double(timestamp) / 1000) }

    func follows(_ previous: ChatMessage?, calendar: Calendar) -> Bool {
        guard let previous, kind != "poke", previous.kind != "poke",
              previous.own == own, previous.senderName == senderName,
              previous.senderUid == senderUid, own || !senderUid.isEmpty,
              previous.status != .failed, status != .failed,
              timestamp >= previous.timestamp, timestamp - previous.timestamp < 300_000 else { return false }
        return calendar.isDate(date, inSameDayAs: previous.date)
    }
}

private struct ChatDates {
    let now: Date
    let locale: Locale
    let calendar = Calendar.current

    func heading(_ date: Date) -> String {
        let today = calendar.startOfDay(for: now)
        switch calendar.dateComponents([.day], from: calendar.startOfDay(for: date), to: today).day {
        case 0: return L10n.string("chat_today")
        case 1: return L10n.string("chat_yesterday")
        default:
            let format = Date.FormatStyle().month(.wide).day().locale(locale)
            return date.formatted(calendar.isDate(date, equalTo: now, toGranularity: .year) ? format : format.year())
        }
    }
}

// Measure the selectable text itself. The clock stays outside its selection range.
struct TimedMessage: UIViewRepresentable {
    var styledText: NSAttributedString? = nil
    let message: ChatMessage
    let width: CGFloat
    @Environment(\.appPalette) private var palette
    @ScaledMetric(relativeTo: .body) private var bodySize = 17.0
    @ScaledMetric(relativeTo: .caption) private var timeSize = 12.0

    func makeUIView(context: Context) -> Bubble { Bubble() }

    func updateUIView(_ view: Bubble, context: Context) {
        let date = message.date
        let body = styledText ?? NSAttributedString(string: message.text, attributes: [
            .font: UIFont.systemFont(ofSize: bodySize),
            .foregroundColor: UIColor(message.own ? palette.onFill : palette.text)
        ])
        view.clock.textColor = UIColor(palette.messageTime(own: message.own))
        view.clock.accessibilityLabel = date.formatted(Date.FormatStyle(date: .long, time: .shortened).locale(context.environment.locale))
        view.configure(text: body, time: date.formatted(.dateTime.hour(.twoDigits(amPM: .abbreviated)).minute(.twoDigits)),
                       width: width, bodySize: bodySize, timeSize: timeSize)
    }

    final class Bubble: UIView {
        // Use the same line fragment API on iOS 15 and newer without switching text engines mid-layout.
        let body: UITextView = {
            if #available(iOS 16, *) { return UITextView(usingTextLayoutManager: false) }
            return UITextView()
        }()
        let clock = UILabel()
        private var measured = CGSize.zero
        private var limit: CGFloat = 0
        override var intrinsicContentSize: CGSize { measured }

        override init(frame: CGRect) {
            super.init(frame: frame)
            body.isEditable = false
            body.isScrollEnabled = false
            body.backgroundColor = .clear
            body.textContainerInset = .zero
            body.textContainer.lineFragmentPadding = 0
            clock.numberOfLines = 0
            addSubview(body)
            addSubview(clock)
        }

        required init?(coder: NSCoder) { fatalError() }

        func configure(text: NSAttributedString, time: String, width: CGFloat, bodySize: CGFloat, timeSize: CGFloat) {
            let changed = body.attributedText != text
            guard limit != width || changed || clock.text != time || clock.font.pointSize != timeSize else { return }
            limit = width
            if changed { body.attributedText = text }
            let font = UIFont.systemFont(ofSize: bodySize)
            clock.font = .systemFont(ofSize: timeSize)
            clock.text = time
            let available = max(1, width - 24)
            let bounds = CGSize(width: available, height: .greatestFiniteMagnitude)
            let stamp = clock.sizeThatFits(bounds)
            body.frame = CGRect(origin: .zero, size: CGSize(width: available, height: body.sizeThatFits(bounds).height))
            let layout = body.layoutManager
            layout.ensureLayout(for: body.textContainer)
            let used = layout.usedRect(for: body.textContainer)
            var range = NSRange()
            let last = layout.numberOfGlyphs > 0
                ? layout.lineFragmentUsedRect(forGlyphAt: layout.numberOfGlyphs - 1, effectiveRange: &range) : .zero
            let end = text.string.last?.isNewline == true ? 0 : ceil(last.maxX)
            let needed = end + 8 + stamp.width - 2
            let inline = needed <= available && stamp.height <= ceil(font.lineHeight)
            let contentWidth = max(ceil(used.maxX), inline ? needed : stamp.width)
            let height = body.bounds.height + 18 + (inline ? 0 : stamp.height)
            measured = CGSize(width: min(width, contentWidth + 24), height: height)
            // Limit the selection hit area to the text, excluding the trailing clock.
            body.frame.origin = CGPoint(x: 12, y: 9)
            if range.location == 0 {
                body.frame.size.width = min(available, max(1, ceil(used.maxX)))
            }
            clock.frame = CGRect(x: measured.width - stamp.width - 10, y: height - stamp.height - 7,
                                 width: stamp.width, height: stamp.height)
            invalidateIntrinsicContentSize()
        }
    }
}

private struct ChatMeasurement: Equatable {
    let target: ServerConnectionTarget?
    let lastID: String?
    let range: UnreadRange?
    let ready: Bool
    let size: CGSize
    let category: ContentSizeCategory
    var height: CGFloat { size.height }
    let atEnd: Bool
    let pickerVisible: Bool
    let active: Bool
}

// Transfer only reading intent between the native push destination and the inline pane.
// UIKit objects, visibility and draft tokens stay with their original view.
private struct ChannelPageID: Hashable {
    let server: ServerConnectionTarget?
    let conversation: String
}

private final class ConversationReadings {
    private var values: [String: ChannelReading] = [:]
    subscript(id: String) -> ChannelReading {
        if let saved = values[id] { return saved }
        let saved = ChannelReading()
        values[id] = saved
        return saved
    }
}

final class ChannelReading {
    var owner: UUID?
    var actions = false
    var opened = false
    var connection: ServerConnectionTarget?
    var conversation: String?
    var anchor: (id: String, fraction: CGFloat)?
    var follow = true
    var divider: String?
    var selection: NSRange?
    var editing = false
}

private struct ChatPeerTitle: View {
    let member: Member
    let live: Member?
    var body: some View {
        let peer = live ?? member
        return HStack(spacing: 8) {
            Avatar(name: peer.name, path: peer.avatarPath ?? member.avatarPath,
                   speaking: live?.speaking ?? false, size: 30, member: live).accessibilityHidden(true)
            Text(peer.name).font(.headline).lineLimit(1).accessibilityLabel(peer.accessibilityLabel)
        }
    }
}

// Keep only the visible history pixels during a pane change. The old editor,
// scroll observer and read receipt token leave with their keyed ChatView.
@MainActor final class ChatPaneMotion: ObservableObject {
    weak var viewport: UIView?
    struct Departure {
        let image: UIView
        let destination: String
        let wasPrivate: Bool
    }
    @Published private(set) var departure: Departure?

    func clear(_ image: UIView) {
        if departure?.image === image { departure = nil }
    }

    func capture(to destination: String?, fromPrivate: Bool) {
        departure = nil
        guard let destination, let viewport, let window = viewport.window,
              window.rootViewController?.presentedViewController == nil else { return }
        let rect = viewport.convert(viewport.bounds, to: window).intersection(window.bounds)
        guard !rect.isEmpty, let image = window.resizableSnapshotView(
            from: rect, afterScreenUpdates: false, withCapInsets: .zero) else { return }
        departure = Departure(image: image, destination: destination, wasPrivate: fromPrivate)
        // Discard even if navigation is immediately interrupted by a reflow.
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { [weak self, weak image] in
            if let image { self?.clear(image) }
        }
    }
}

private struct PaneRoute: Equatable {
    let name: String
    let tool: Bool
    let depth: Int

    init(_ name: String, tool: Bool = false, depth: Int = 0) {
        self.name = name
        self.tool = tool
        self.depth = depth
    }

    func direction(from old: Self) -> Int {
        if tool != old.tool { return tool ? 1 : -1 }
        return name == old.name ? (depth - old.depth).signum() : 0
    }
}

// Capture only the departing pixels. The editor, sliders and read observers
// belong exclusively to the live route, including during a quick reversal.
private struct PaneChange: ViewModifier {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.appPalette) private var palette
    @StateObject private var motion = ChatPaneMotion()
    @State private var previous: PaneRoute?
    @State private var direction = 0
    @State private var arrived = true
    let route: PaneRoute

    func body(content: Content) -> some View {
        GeometryReader { proxy in
            let width = proxy.size.width
            let image = motion.departure?.image
            let start: CGFloat = direction > 0 ? 1 : direction < 0 ? -0.22 : 0
            ZStack {
                content.background(palette.background)
                    .offset(x: arrived ? 0 : width * start)
                    .zIndex(direction > 0 ? 1 : 0)
                if let image {
                    ChatPaneStill(image: image).id(ObjectIdentifier(image))
                        .frame(width: width, height: proxy.size.height)
                        .offset(x: arrived ? width * (direction < 0 ? 1 : direction > 0 ? -0.22 : 0) : 0)
                        .opacity(arrived ? (direction == 0 ? 0 : direction > 0 ? 0.65 : 1) : 1)
                        .allowsHitTesting(false).accessibilityHidden(true)
                }
            }
            .clipped()
            .overlay(ChatPaneViewport(motion: motion).allowsHitTesting(false))
            .onAppear { previous = route }
            .onChange(of: route) { next in
                defer { previous = next }
                guard let previous else { return }
                motion.capture(to: next.name, fromPrivate: false)
                direction = reduceMotion ? 0 : next.direction(from: previous)
                arrived = motion.departure == nil
            }
            .task(id: image.map(ObjectIdentifier.init)) {
                guard let image else { return }
                let duration = direction == 0 ? 0.18 : direction > 0 ? 0.32 : 0.28
                withAnimation(.timingCurve(0.2, 0, 0, 1, duration: duration)) { arrived = true }
                try? await Task.sleep(nanoseconds: UInt64(duration * 1_000_000_000))
                motion.clear(image)
            }
        }
    }
}

private struct ChatPaneViewport: UIViewRepresentable {
    let motion: ChatPaneMotion
    func makeUIView(context: Context) -> UIView {
        let view = UIView()
        motion.viewport = view
        return view
    }
    func updateUIView(_ uiView: UIView, context: Context) {}
}

private struct ChatPaneStill: UIViewRepresentable {
    let image: UIView
    func makeUIView(context: Context) -> UIView { image }
    func updateUIView(_ view: UIView, context: Context) {}
}

struct ChatView: View {
    @Environment(\.phoneLandscapeHeight) private var landscapeHeight
    @Environment(\.sizeCategory) private var category
    @State private var positioned = false
    @State private var atEnd = true
    @State private var openingDivider: String?

    private var unreadRange: UnreadRange? {
        client.unread.serverId == client.state.serverId ? client.unread.ranges?[conversation] : nil
    }

    @State private var now = Date()
    @Environment(\.locale) private var locale
    @Environment(\.appPalette) private var palette
    @ObservedObject var client: Client
    let title: String
    let conversation: String
    var member: Member? = nil
    var channel: Channel? = nil
    var embedded = false
    var windowed = false
    var paneMotion: ChatPaneMotion?
    @State private var arrived = false
    var activePage = true
    var showPTT = true
    var reading: ChannelReading?
    var onInteraction: () -> Void = {}
    @State private var text = ""
    @State private var expanded = false
    @State private var actionsHeight: CGFloat = 0
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.accessibilityReduceTransparency) private var reduceTransparency
    @State private var chatToken = UUID()
    @State private var draftToken: UUID?
    @State private var waitingForChannel = false
    @State private var openedTarget: ServerConnectionTarget?
    @State private var openedConversation: String?
    @Environment(\.dismiss) private var dismiss
    private var messages: [ChatMessage] { client.messages(in: conversation) }
    private var showsSenderName: Bool { channel != nil }
    private var available: Bool {
        guard client.connected, openedTarget == nil || openedTarget == client.state.serverConnectionTarget else { return false }
        if channel != nil { return client.state.currentChannelConversation == conversation }
        if member != nil { return currentMember != nil }
        return false
    }
    private var actionsAnimation: Animation? {
        reduceMotion ? nil : .timingCurve(0.42, 0, 0.58, 1, duration: 0.25)
    }

    @State private var mentionCursor: Int?
    @State private var marks: [DraftMention] = []
    @State private var inputHandle = MentionInput()

    private var queryRange: NSRange? {
        guard channel != nil, activePage, available, let cursor = mentionCursor, cursor > 0,
              cursor <= text.utf16.count else { return nil }
        let source = text as NSString
        let start = source.range(of: "@", options: .backwards, range: NSRange(location: 0, length: cursor))
        guard start.location != NSNotFound, cursor - start.location <= 129,
              start.location == 0 || source.substring(with: NSRange(location: start.location - 1, length: 1)).first?.isWhitespace == true,
              !marks.contains(where: { NSLocationInRange(start.location, $0.range) }) else { return nil }
        let range = NSRange(location: start.location, length: cursor - start.location)
        return source.substring(with: range).contains("\n") ? nil : range
    }

    private func insertMention(_ peer: Member?, range: NSRange) {
        guard let token = draftToken, range == queryRange, currentDraft(token) == text,
              let input = inputHandle.view, input.isFirstResponder, input.markedTextRange == nil,
              input.selectedRange == NSRange(location: NSMaxRange(range), length: 0) else { return }
        let label = "@" + (peer?.name ?? "everyone")
        let mark = DraftMention(range: NSRange(location: range.location, length: label.utf16.count),
                                client: peer?.id ?? 0, uid: peer?.uid ?? "_")
        let value = (text as NSString).replacingCharacters(in: range, with: label + " ")
        guard client.chatDrafts.edit(value, token: token, adding: mark) else { return }
        marks = client.chatDrafts.mentions(token)
        text = value
        input.text = value
        input.selectedRange = NSRange(location: NSMaxRange(mark.range) + 1, length: 0)
        mentionCursor = nil
        onInteraction()
    }

    private struct MentionOptions {
        let range: NSRange
        let query: String
        let everyone: Bool
        let people: [Member]
        var count: Int { people.count + (everyone ? 1 : 0) }
    }

    private var mentionOptions: MentionOptions? {
        guard let range = queryRange, let channel else { return nil }
        let query = String((text as NSString).substring(with: range).dropFirst())
        let everyone = query.isEmpty || "everyone".localizedCaseInsensitiveContains(query)
        let people = client.state.clients.filter {
            $0.channel == channel.id && $0.id != client.state.ownClient && $0.uid?.isEmpty == false &&
            !client.isBlocked($0.uid) && (query.isEmpty || $0.name.localizedCaseInsensitiveContains(query))
        }
        guard everyone || !people.isEmpty else { return nil }
        return MentionOptions(range: range, query: query, everyone: everyone, people: people)
    }

    @State private var pickerOnScreen = false

    private func mentionPicker(_ options: MentionOptions?, height: CGFloat) -> some View {
        let visible = options != nil
        return ZStack(alignment: .bottom) {
            if let options {
                VStack(spacing: 0) {
                    ScrollView {
                        LazyVStack(spacing: 0) {
                            if options.everyone { mentionOption(nil, range: options.range) }
                            ForEach(options.people) { peer in mentionOption(peer, range: options.range) }
                        }
                    }
                    .id(options.query)
                }
                .frame(maxWidth: 732)
                .frame(height: min(mentionRowHeight * CGFloat(options.count), 198, max(0, height - 8)))
                // A single filtered row can sit directly over another line of text.
                .background(palette.card.opacity(palette.glass && !reduceTransparency ? 0.58 : 1),
                            in: RoundedRectangle(cornerRadius: palette.cardRadius))
                .appGlass(palette, radius: palette.cardRadius)
                .shadow(color: .black.opacity(palette.glass ? 0 : 0.16), radius: 4, y: 2)
                .padding(.horizontal, 12).padding(.vertical, 4)
                .onAppear { pickerOnScreen = true }
                .onDisappear { pickerOnScreen = false }
                .transition(.scale(scale: 0.94, anchor: .bottom).combined(with: .opacity))
            }
        }
        .animation(reduceMotion ? nil : .easeOut(duration: visible ? 0.15 : 0.12), value: visible)
        .allowsHitTesting(visible)
    }

    @ScaledMetric(relativeTo: .body) private var mentionRowHeight: CGFloat = 52

    private func mentionOption(_ peer: Member?, range: NSRange) -> some View {
        Button { insertMention(peer, range: range) } label: {
            HStack(spacing: 10) {
                if let peer {
                    Avatar(name: peer.name, path: peer.avatarPath, speaking: peer.speaking, size: 30, member: peer)
                        .accessibilityHidden(true)
                } else {
                    AppIcon(name: "members", size: 21).frame(width: 30, height: 30).accessibilityHidden(true)
                }
                VStack(alignment: .leading, spacing: 1) {
                    Text(verbatim: peer?.name ?? "@everyone").font(.body.weight(.semibold)).lineLimit(1)
                    if peer == nil {
                        Text(L10n.string("mention_all_hint")).font(.caption).foregroundStyle(palette.muted).lineLimit(1)
                    }
                }
                Spacer(minLength: 0)
            }.padding(.horizontal, 12).frame(height: mentionRowHeight).contentShape(Rectangle())
        }.buttonStyle(ChatActionsButtonStyle()).foregroundStyle(palette.text)
    }

    private func chatControls(privateAmount: CGFloat, keyboardVisible: Bool) -> some View {
        let editorToken = draftToken
        let showsActions = member != nil && !client.isBlocked(member?.uid)
        let expandSendTarget = landscapeHeight > 0 && member == nil && !palette.glass
        let sendEnabled = available && editorToken != nil &&
            !text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        return VStack(spacing: 0) {
            if !palette.glass { Divider() }
            if showPTT && !keyboardVisible { PushToTalkBar(client: client, active: activePage).transition(.identity) }
            Group {
                if client.isBlocked(member?.uid) {
                    Text(L10n.string("error_member_blocked")).foregroundStyle(palette.muted)
                        .frame(maxWidth: .infinity, minHeight: 38).padding(10)
                        .appGlass(palette, radius: 22)
                } else {
                    HStack(alignment: .bottom, spacing: palette.glass ? 8 * privateAmount : 0) {
                        if member != nil || privateAmount > 0 {
                            Button {
                                historyScroll.scroll?.window?.endEditing(false)
                                onInteraction()
                                expanded.toggle()
                            } label: {
                                // The shared 24 pt asset has 4 pt of padding on each side.
                                AppIcon(name: "plus", size: palette.glass ? 16 : 24)
                                    .rotationEffect(.degrees(expanded ? 45 : 0))
                                    .animation(actionsAnimation, value: expanded)
                                    .frame(width: 44, height: 44)
                                    .compositingGroup()
                                    .contentShape(Rectangle())
                            }
                            .buttonStyle(ChatActionsButtonStyle())
                            .foregroundStyle(palette.text)
                            .appGlass(palette, radius: 22, interactive: true)
                            .disabled(member == nil)
                            .accessibilityHidden(member == nil)
                            .scaleEffect(0.75 + 0.25 * privateAmount)
                            .opacity(privateAmount)
                            .frame(width: max(0, 44 * privateAmount))
                            .accessibilityLabel(expanded ? L10n.string("action_close") + " " + L10n.string("chat_actions") : L10n.string("chat_actions"))
                        }
                        HStack(alignment: .bottom, spacing: palette.glass ? 0 : 10) {
                            ChatComposer(placeholder: L10n.string("chat_input_placeholder"), text: Binding(
                                get: { text }, set: { value in
                                    guard let editorToken, client.chatDrafts.isOpen(editorToken, conversation: conversation) else { return }
                                    guard client.chatDrafts.edit(value, token: editorToken) else { return }
                                    onInteraction()
                                    marks = client.chatDrafts.mentions(editorToken)
                                    text = value
                                }), currentDraft: { currentDraft(editorToken) },
                                onFocus: { expanded = false; onInteraction() }, reading: reading,
                                owner: editorToken == nil ? nil : chatToken, mentionInput: channel == nil ? nil : inputHandle,
                                marks: marks, cursor: $mentionCursor)
                                .padding(.vertical, member != nil && !palette.glass ? 5 : 0)
                            Button { send(draftToken: editorToken) } label: {
                                let icon = AppIcon(name: "send", size: 22)
                                if palette.glass {
                                    icon.foregroundStyle(sendEnabled ? palette.onFill : palette.muted)
                                        .frame(width: 38, height: 30)
                                        .background(sendEnabled ? palette.fill : palette.selected, in: Capsule())
                                        .frame(width: 52, height: 44).contentShape(Rectangle())
                                } else {
                                    let side: CGFloat = member == nil && !expandSendTarget ? 38 : 44
                                    icon.frame(width: side, height: side).contentShape(Rectangle())
                                        .foregroundStyle(sendEnabled ? palette.text : palette.muted)
                                }
                            }
                            .disabled(!sendEnabled)
                            .accessibilityLabel(L10n.string("action_send"))
                            // Use the existing gap for a 44 pt target without moving the icon.
                            .padding(expandSendTarget ? -3 : 0)
                        }
                        .appGlass(palette, radius: 22)
                    }
                    .padding(.leading, palette.glass ? 0 : 10 * (1 - privateAmount))
                    .padding(.trailing, palette.glass ? 0 : 10)
                    .padding(.vertical, palette.glass ? 0 : member == nil ? 10 : 7)
                }
            }
            .padding(.horizontal, palette.glass ? 16 : 0)
            .padding(.vertical, palette.glass ? 6 : 0)
            .frame(maxWidth: 760)
            .frame(maxWidth: .infinity)
            .background(palette.glass ? .clear : palette.bottom)
            if showsActions {
                ChatMotionProgress(animatableData: expanded ? 1 : 0) { progress in
                    actionsPanel(progress: progress)
                }
                .animation(actionsAnimation, value: expanded)
                .zIndex(-1) // The blur extends behind the composer.
            }
        }
    }

    private func actionsPanel(progress: CGFloat) -> some View {
        let frosted = palette.glass && !reduceTransparency
        return LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 0), count: 4)) {
            Button {
                guard let peer = currentMember, let connection = client.state.serverConnectionTarget else { return }
                client.promptPoke(MemberTarget(connection: connection, member: peer)) { expanded = false }
            } label: {
                VStack(spacing: 7) {
                    Group {
                        if client.pokeCompletion != nil { ProgressView() }
                        else { AppIcon(name: "poke", size: 28) }
                    }.frame(width: 56, height: 56)
                        .background(palette.glass ? .clear : palette.card, in: RoundedRectangle(cornerRadius: 16))
                        .appGlass(palette, radius: 16, interactive: true)
                    Text(L10n.string("poke")).font(.caption.weight(.medium))
                }.foregroundStyle(palette.text)
            }.disabled(currentMember?.volumeToken == nil || client.pokeCompletion != nil)
        }
        .padding(.vertical, 20)
        .fixedSize(horizontal: false, vertical: true)
        .background(GeometryReader { proxy in
            Color.clear.preference(key: ChatActionsHeightKey.self, value: proxy.size.height)
        })
        .onPreferenceChange(ChatActionsHeightKey.self) { actionsHeight = $0 }
        // Keep the first row attached to the composer and clip only at the bottom.
        .frame(height: actionsHeight * progress, alignment: .top)
        .clipped()
        .contentShape(Rectangle())
        .background(progress > 0 && !frosted ? palette.bottom : .clear)
        .allowsHitTesting(expanded)
        .accessibilityHidden(!expanded)
        .background(alignment: .bottom) {
            if frosted && progress > 0 {
                // Start behind the last line of the composer, below the controls in z-order.
                actionsBackdrop
                    .frame(height: actionsHeight * progress + 50)
                    .opacity(progress)
                    .allowsHitTesting(false)
                    .accessibilityHidden(true)
                    .transition(.identity)
            }
        }
    }

    private var actionsBackdrop: some View {
        ChatActionsBlur()
            .mask {
                LinearGradient(stops: [
                    .init(color: .clear, location: 0),
                    .init(color: .black, location: 0.22)
                ], startPoint: .top, endPoint: .bottom)
            }
            .overlay {
                LinearGradient(stops: [
                    .init(color: .clear, location: 0),
                    .init(color: palette.background.opacity(palette.increasedContrast ? 0.66 : 0.42), location: 0.3),
                    .init(color: palette.background.opacity(palette.increasedContrast ? 0.85 : 0.68), location: 1)
                ], startPoint: .top, endPoint: .bottom)
            }
            .ignoresSafeArea(.container, edges: .bottom)
    }

    @State private var historyScroll = ChatHistoryScroll()
    @State private var controlsHeight: CGFloat = 0
    @State private var bounceHeight: CGFloat?

    private func peerTitle(_ member: Member) -> some View {
        ChatPeerTitle(member: member, live: currentMember)
    }

    private static let headerHeight: CGFloat = 54

    @available(iOS 26, *)
    private func chatHeader() -> some View {
        ZStack {
            Group {
                if let member, palette.glass {
                    peerTitle(member)
                        .padding(.horizontal, 12)
                        .frame(minHeight: 44)
                        .glassEffect(.regular, in: .capsule)
                } else if let member {
                    peerTitle(member)
                } else {
                    Text(title).font(.headline).lineLimit(1)
                }
            }
            .accessibilityAddTraits(.isHeader)
            .padding(.leading, windowed ? 128 : 76)
            .padding(.trailing, 76)
            HStack {
                Button { dismiss() } label: {
                    AppIcon(name: "navigation-back", size: 20)
                        .frame(width: 44, height: 44).contentShape(Circle())
                }
                .buttonStyle(.plain)
                .glassEffect(.regular.interactive(), in: .circle)
                .accessibilityLabel(L10n.string("action_back"))
                .accessibilitySortPriority(1)
                Spacer()
            }.padding(.leading, windowed ? 68 : 16)
        }
        .frame(height: Self.headerHeight)
    }

    private func measuredControls(_ amount: CGFloat, keyboardVisible: Bool = false) -> some View {
        chatControls(privateAmount: amount, keyboardVisible: keyboardVisible)
            .background(GeometryReader { proxy in
                Color.clear.preference(key: ChatControlsHeightKey.self, value: proxy.size.height)
            })
            .onPreferenceChange(ChatControlsHeightKey.self) { controlsHeight = $0 }
    }

    private var chatContent: some View {
        history.overlay {
            GeometryReader { viewport in
                // The pushed chat has its own viewport. Allow for the native header.
                let keyboard = !embedded && viewport.size.height < landscapeHeight - 80
                measuredControls(member == nil ? 0 : 1, keyboardVisible: keyboard)
                    .frame(maxHeight: .infinity, alignment: .bottom)
            }
        }
    }

    private func movingContent(_ paneMotion: ChatPaneMotion) -> some View {
        let isPrivate = member != nil
        let departure = paneMotion.departure
        let previousHistory = departure?.destination == conversation ? departure?.image : nil
        let moving = previousHistory != nil && !reduceMotion && departure?.wasPrivate != isPrivate
        let amount: CGFloat = isPrivate ? 1 : 0
        return ChatMotionProgress(animatableData: arrived || previousHistory == nil ? 1 : 0) { progress in
            let fraction = moving ? (isPrivate ? progress : 1 - progress) : amount
            return GeometryReader { bounds in
                let width = bounds.size.width
                history
                    .background(palette.background)
                    .offset(x: moving ? width * (isPrivate ? 1 - progress : -0.22 * (1 - progress)) : 0)
                    .opacity(moving ? 1 : progress)
                    .zIndex(isPrivate && moving ? 1 : 0)
                if let previousHistory {
                    ChatPaneStill(image: previousHistory)
                        .frame(width: width, height: max(0, bounds.size.height - controlsHeight))
                        .offset(x: moving ? width * (isPrivate ? -0.22 : 1) * progress : 0)
                        .opacity(moving ? (isPrivate ? 1 - 0.35 * progress : 1) : 1 - progress)
                        .allowsHitTesting(false).accessibilityHidden(true)
                }
            }
            .clipped()
            .overlay {
                ChatPaneViewport(motion: paneMotion)
                    .padding(.bottom, controlsHeight).allowsHitTesting(false)
            }
            .overlay(alignment: .bottom) { measuredControls(fraction) }
        }
        .task(id: previousHistory != nil) {
            guard let previousHistory else { return }
            let duration = moving ? (isPrivate ? 0.32 : 0.28) : 0.18
            withAnimation(.timingCurve(0.2, 0, 0, 1, duration: duration)) { arrived = true }
            try? await Task.sleep(nanoseconds: UInt64(duration * 1_000_000_000))
            paneMotion.clear(previousHistory)
        }
    }

    var body: some View {
        Group {
            if let paneMotion {
                movingContent(paneMotion)
            } else if embedded {
                chatContent
            } else if #available(iOS 26, *) {
                // Keep the same hidden navigation bar as Home. During interactive
                // pop the header now travels with the page, including on cancel.
                chatContent
                    .padding(.top, palette.glass ? 0 : Self.headerHeight)
                    .overlay(alignment: .top) { chatHeader() }
                    .navigationBarHidden(true)
                    .background(ChatPopGestures().allowsHitTesting(false))
            } else {
                chatContent
                    .navigationBarHidden(false)
                    .navigationBarTitleDisplayMode(.inline)
                    .navigationTitle("")
                    .toolbar {
                        ToolbarItem(placement: .principal) {
                            if let member { peerTitle(member) }
                            else { Text(title).font(.headline) }
                        }
                    }
            }
        }
        .background(palette.background.ignoresSafeArea())
        .foregroundStyle(palette.text)
        .onAppear {
            guard openedTarget == nil else { return }
            if (showsSenderName && !available) || (reading != nil && client.state.serverConnectionTarget == nil) {
                if reading == nil { dismiss() }
                else { waitingForChannel = true }
                return
            }
            attachChat()
        }
        .onChange(of: activePage) { active in
            if active && (reading == nil || reading?.owner == chatToken) { activateChat() }
            else if let token = draftToken {
                client.chatDrafts.close(token)
                draftToken = nil
            }
        }
        .onDisappear {
            if client.openPrivateUID == member?.uid && (reading == nil || reading?.owner == chatToken) { client.openPrivateUID = nil }
            if reading?.owner == chatToken { reading?.owner = nil }
            waitingForChannel = false
            historyScroll.reading = nil
            bounceHeight = nil
            historyScroll.report = nil
            historyScroll.observation = nil
            historyScroll.scroll = nil
            if let token = self.draftToken { client.chatDrafts.close(token) }
            self.draftToken = nil
            if let openedTarget, let openedConversation {
                client.setChatVisible(server: openedTarget.serverId, conversation: openedConversation, token: chatToken,
                                      visible: false, connectionId: openedTarget.connectionId)
            }
            openedTarget = nil
            openedConversation = nil
        }
        .onChange(of: client.state.serverConnectionTarget) { target in
            if waitingForChannel && target != nil && member != nil { attachChat() }
        }
        .onChange(of: NavigationSession(client.state)) { session in
            guard let openedTarget, !session.retrying(openedTarget) else { return }
            if reading == nil && (session.server != openedTarget || (channel != nil && !available)) { dismiss() }
        }
        .onChange(of: expanded) { value in
            if reading?.owner == chatToken { reading?.actions = value }
        }
        .onChange(of: client.isBlocked(member?.uid)) { if $0 { expanded = false } }
        .onChange(of: conversation) { conversation in
            if let openedConversation, openedConversation != conversation { dismiss() }
        }
        .onChange(of: available) { available in
            if reading == nil && channel != nil && !available && !NavigationSession(client.state).retrying(openedTarget) { dismiss() }
            // A compact host can first appear during a same-connection
            // retry. Do not register an editor until the channel is confirmed.
            if waitingForChannel && available { attachChat() }
            else if activePage && available && draftToken == nil { activateChat() }
        }
    }

    private func historyRow(_ message: ChatMessage, index: Int, rows: [ChatMessage], first: String?,
                            dates: ChatDates, bubbleWidth: CGFloat) -> some View {
        let previous = index > 0 ? rows[index - 1] : nil
        let next = index + 1 < rows.count ? rows[index + 1] : nil
        let continuation = message.id != first && message.follows(previous, calendar: dates.calendar)
        let last = next?.id == first || next?.follows(message, calendar: dates.calendar) != true
        let newDay = previous.map { !dates.calendar.isDate($0.date, inSameDayAs: message.date) } ?? true
        return VStack(spacing: 0) {
            if newDay {
                Text(dates.heading(message.date))
                    .font(.footnote.weight(.medium)).foregroundStyle(palette.muted)
                    .padding(.bottom, 12)
            }
            if message.id == first {
                HStack(spacing: 8) {
                    Rectangle().fill(palette.border).frame(height: 1)
                    Text(L10n.string("chat_unread_divider"))
                        .font(.footnote.weight(.medium)).foregroundStyle(palette.muted)
                        .layoutPriority(1)
                    Rectangle().fill(palette.border).frame(height: 1)
                }.padding(.bottom, 12)
            }
            messageRow(message, first: !continuation, last: last, width: bubbleWidth)
        }
        .padding(.top, index == 0 ? 2 : newDay ? 16 : continuation ? 4 : 12)
        .background(ChatRowProbe(id: message.id, history: historyScroll).allowsHitTesting(false))
        .id(message.id)
    }

    private func jumpButton(_ jump: @escaping () -> Void) -> some View {
        let count = client.unread.serverId == client.state.serverId ? client.unread.count(in: conversation) : 0
        let action = L10n.string("chat_jump_latest")
        let label = L10n.format("chat_new_count", count)
        return Button(action: { onInteraction(); jump() }) {
            HStack(spacing: 6) {
                AppIcon(name: "arrow-down", size: 20)
                if count > 0 { Text(label).font(.footnote.weight(.semibold)) }
            }
            .padding(.horizontal, 14).padding(.vertical, 8)
            .frame(minHeight: 48)
            .background(palette.glass ? palette.card.opacity(0.72) : palette.card, in: Capsule())
            .contentShape(Capsule())
        }
        .buttonStyle(ChatActionsButtonStyle())
        .foregroundStyle(palette.text)
        .appGlass(palette, radius: 24, interactive: true)
        .shadow(color: .black.opacity(palette.glass ? 0 : 0.16), radius: 4, y: 2)
        .accessibilityLabel(count > 0 ? label : action)
        .accessibilityHint(count > 0 ? action : "")
    }

    @MainActor
    private func updateViewport(_ layout: ChatMeasurement, proxy: ScrollViewProxy) async {
        guard !Task.isCancelled, reading == nil || reading?.owner == chatToken, let target = layout.target, openedConversation == conversation else { return }
        func report(_ visible: Bool, end: Bool = false) {
            // A continuous resize can produce dozens of measurements of the same unread batch.
            let next = ChatHistoryScroll.Report(visible: visible, end: end, lastUnread: layout.range?.last)
            guard historyScroll.report != next else { return }
            historyScroll.report = next
            client.setChatVisible(server: target.serverId, conversation: conversation, token: chatToken,
                                  visible: visible, connectionId: target.connectionId,
                                  atEnd: end, lastUnreadId: layout.range?.last)
        }
        guard layout.active, layout.height > 0, layout.size.width > 0 else { report(false); return }
        guard layout.ready, controlsHeight > 0, let last = layout.lastID else { report(true); return }
        let resized = historyScroll.size != layout.size || historyScroll.category != layout.category
        if layout.pickerVisible || resized || !layout.atEnd || !positioned { report(true) }
        // Wait for the lazy stack, insets and any interactive navigation to settle.
        // A cancelled task must never re-register a page that just disappeared.
        func stillCurrent() -> Bool {
            !Task.isCancelled && (reading == nil || reading?.owner == chatToken) && openedTarget == target && client.appActive &&
                client.state.serverConnectionTarget == target && openedConversation == conversation
        }
        if resized { try? await Task.sleep(nanoseconds: 45_000_000) }
        guard stillCurrent(), let scroll = historyScroll.scroll, scroll.window != nil else { return }
        // A cancelled interactive pop can restore a different keyboard inset.
        // Never move the reading position against a live navigation gesture.
        while positioned, stillCurrent(), historyScroll.transitioning {
            try? await Task.sleep(nanoseconds: 50_000_000)
        }
        guard stillCurrent(), historyScroll.scroll === scroll else { return }
        let reflow = historyScroll.size.width != layout.size.width || historyScroll.category != layout.category
        let anchor = historyScroll.anchor
        let restore = positioned && reflow && !historyScroll.follow && !historyScroll.busy
        if !positioned {
            openingDivider = layout.range?.first
            if let first = layout.range?.first {
                proxy.scrollTo(first, anchor: .top)
            } else if !historyScroll.tailVisible(last, height: layout.height) {
                proxy.scrollTo(chatToken, anchor: .bottom)
            }
            positioned = true
        } else if restore, let anchor {
            proxy.scrollTo(anchor.id, anchor: .top)
        } else if resized && historyScroll.follow && layout.range == nil && !historyScroll.busy &&
                    !historyScroll.isAtBottom(visibleHeight: layout.height) {
            proxy.scrollTo(chatToken, anchor: .bottom)
        }
        try? await Task.sleep(nanoseconds: 34_000_000)
        guard stillCurrent(), historyScroll.scroll === scroll else { return }
        if restore, let anchor, !historyScroll.busy { historyScroll.align(anchor, in: scroll) }
        historyScroll.size = layout.size
        historyScroll.category = layout.category
        // Do not infer a visible tail from estimated contentSize or an empty list.
        while stillCurrent(), historyScroll.busy || historyScroll.transitioning {
            try? await Task.sleep(nanoseconds: 50_000_000)
        }
        guard stillCurrent(), historyScroll.scroll === scroll, let window = scroll.window,
              window.isKeyWindow, scroll.bounds.width > 0, scroll.bounds.height > 0,
              window.bounds.intersects(scroll.convert(scroll.bounds, to: window)) else { return }
        let end = historyScroll.tailVisible(last, height: layout.height)
        // A window transition can clip the last lazy row even though the
        // scroll view is still at the bottom. Report only measured visibility,
        // but do not turn that intermediate frame into a new reading position.
        let pendingTail = !end && historyScroll.follow && layout.range == nil &&
            historyScroll.isAtBottom(visibleHeight: layout.height)
        if !pendingTail {
            historyScroll.capture(height: layout.height, end: end)
        }
        reading?.divider = openingDivider
        // An unplaced tail is not proof of unread content or a reason to show
        // the jump button. Only the measured row can acknowledge a read.
        historyScroll.atEnd = end || pendingTail
        atEnd = historyScroll.atEnd
        // Keep the physical scroll position independent from read acknowledgement.
        report(true, end: end && !layout.pickerVisible)
    }

    private func jumpMention(_ id: String, proxy: ScrollViewProxy) {
        guard activePage, available, let target = openedTarget else { return }
        onInteraction()
        proxy.scrollTo(id, anchor: .center)
        Task { @MainActor in
            for _ in 0..<12 {
                try? await Task.sleep(nanoseconds: 40_000_000)
                guard activePage, client.appActive, !pickerOnScreen, target == client.state.serverConnectionTarget,
                      let scroll = historyScroll.scroll, scroll.window != nil else { return }
                guard let row = historyScroll.rows.allObjects.first(where: { $0.id == id && $0.isDescendant(of: scroll) }),
                      row.convert(row.bounds, to: scroll).intersects(scroll.bounds.inset(by: scroll.adjustedContentInset)) else { continue }
                try? client.send(["type": "read_mention", "server": target.serverId, "connectionId": target.connectionId,
                                  "conversation": conversation, "token": chatToken.uuidString, "id": id])
                break
            }
        }
    }

    @ViewBuilder private func historyActions(_ proxy: ScrollViewProxy) -> some View {
        let ids = client.unread.serverId == client.state.serverId ? client.unread.mentionIds?[conversation] ?? [] : []
        VStack(alignment: .trailing, spacing: 6) {
            if let id = ids.first {
                Button { jumpMention(id, proxy: proxy) } label: {
                    Text(verbatim: "@ " + String(ids.count)).font(.footnote.weight(.semibold))
                        .padding(.horizontal, 14).frame(minHeight: 44)
                        .foregroundStyle(palette.onFill).background(palette.fill, in: Capsule())
                }.buttonStyle(ChatActionsButtonStyle())
                    .accessibilityLabel(L10n.string("mention_next")).accessibilityValue(String(ids.count))
            }
            jumpButton { proxy.scrollTo(chatToken, anchor: .bottom) }
        }
        .padding(.horizontal, 12)
        .padding(.bottom, controlsHeight + 12)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: ids.isEmpty ? .bottom : .bottomTrailing)
    }

    private var history: some View {
        let rows = messages
        let dates = ChatDates(now: now, locale: locale)
        let latest = rows.last
        let options = mentionOptions
        let covered = options != nil || pickerOnScreen
        let range = unreadRange
        let ready = range.map { pending in rows.reversed().contains { $0.id == pending.last } } ?? true
        return ScrollViewReader { proxy in
            GeometryReader { viewport in
                let topInset = !embedded && palette.glass ? Self.headerHeight : 0
                let visibleHeight = max(0, viewport.size.height - topInset - controlsHeight)
                let height = bounceHeight ?? visibleHeight
                // Page margins, avatar and gap, then the opposite gutter.
                let bubbleWidth = min(560, max(40, viewport.size.width - 28 - 38 - 46))
                let measurement = ChatMeasurement(target: openedTarget, lastID: latest?.id, range: range, ready: ready,
                    size: CGSize(width: viewport.size.width, height: height), category: category,
                    atEnd: atEnd, pickerVisible: covered, active: activePage && client.appActive && openedTarget == client.state.serverConnectionTarget &&
                        (channel == nil || available))
                if embedded && rows.isEmpty && range == nil && (landscapeHeight == 0 || height >= 32) {
                    Text(L10n.string("chat_no_messages")).font(.subheadline).foregroundStyle(palette.muted)
                        .frame(maxWidth: .infinity).frame(height: height)
                }
                let history = ScrollView {
                    LazyVStack(spacing: 0) {
                        ForEach(Array(rows.enumerated()), id: \.element.id) { index, message in
                            historyRow(message, index: index, rows: rows, first: range?.first ?? openingDivider, dates: dates, bubbleWidth: bubbleWidth)
                        }
                    }
                    .onReceive(NotificationCenter.default.publisher(for: UIApplication.significantTimeChangeNotification)) { _ in now = Date() }
                    .onReceive(NotificationCenter.default.publisher(for: UIApplication.didBecomeActiveNotification)) { _ in now = Date() }
                    .padding(14)
                    .frame(minHeight: height, alignment: .top)
                    // Align the entire history, including unused space below short
                    // conversations. Aligning a newly inserted row can pull the
                    // first message down before the row probe has been laid out.
                    .id(chatToken)
                    .background {
                        Color.clear.contentShape(Rectangle())
                            .onTapGesture { expanded = false; historyScroll.scroll?.window?.endEditing(false) }
                            .accessibilityHidden(true)
                    }
                    .background(ChatHistoryProbe(history: historyScroll, bounceHeight: $bounceHeight, interaction: onInteraction, onDownwardDrag: {
                        if expanded { expanded = false }
                    }) { end in
                        atEnd = end
                    }.allowsHitTesting(false))
                }
                .chatKeyboardDismissal()
                .onChange(of: range?.first) { first in
                    if let first, first != openingDivider { openingDivider = nil }
                }
                .onChange(of: latest) { [previousID = latest?.id] message in
                    guard activePage, positioned, let message, client.appActive, !historyScroll.busy else { return }
                    let inserted = previousID != message.id
                    guard (inserted && message.own) || (atEnd && range == nil) else { return }
                    if inserted && message.own { openingDivider = nil }
                    if !historyScroll.tailVisible(message.id, height: height) {
                        proxy.scrollTo(chatToken, anchor: .bottom)
                    }
                }
                .task(id: positioned && ready && activePage && !covered ? client.mentionJump : nil) {
                    guard positioned, ready, activePage, !covered, let route = client.mentionJump, route.connection == openedTarget,
                          route.conversation == conversation, rows.contains(where: { $0.id == route.id }) else { return }
                    client.mentionJump = nil
                    jumpMention(route.id, proxy: proxy)
                }
                .task(id: measurement) {
                    await updateViewport(measurement, proxy: proxy)
                }
                // Keep the scroll view at full height during interactive dismissal.
                // Changing even the bottom inset during top overscroll can interrupt
                // UIKit's spring. Apply the latest viewport once it returns to range.
                GeometryReader { full in
                    let bottomInset = max(0, full.size.height - topInset - height)
                    history
                        .safeAreaInset(edge: .top, spacing: 0) {
                            Color.clear.frame(height: topInset).allowsHitTesting(false)
                        }
                        .safeAreaInset(edge: .bottom, spacing: 0) {
                            Color.clear.frame(height: bottomInset).allowsHitTesting(false)
                        }
                }
                .ignoresSafeArea(.keyboard, edges: .bottom)
                if positioned && !atEnd, latest != nil, !covered {
                    historyActions(proxy)
                }
                // The picker floats above the controls without changing the history insets.
                mentionPicker(options, height: visibleHeight)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottom)
                    .padding(.bottom, controlsHeight)
            }
        }
    }
    private func attachChat() {
        waitingForChannel = false
        if let reading {
            reading.owner = chatToken
            expanded = reading.actions && !client.isBlocked(member?.uid)
            if reading.opened, let server = client.state.serverConnectionTarget, reading.connection == server {
                text = client.chatDrafts.saved(conversation, server: server)
            }
            if reading.connection == client.state.serverConnectionTarget && reading.conversation == conversation {
                // A pane that followed the tail may have been hidden
                // while a new batch arrived. Position at its first unread
                // row once history is ready, not at the old viewport.
                if let anchor = reading.anchor, !reading.follow || unreadRange == nil {
                    historyScroll.anchor = .init(id: anchor.id, fraction: anchor.fraction)
                    historyScroll.follow = reading.follow
                    openingDivider = reading.divider
                    positioned = true
                }
            } else {
                reading.connection = client.state.serverConnectionTarget
                reading.conversation = conversation
                reading.anchor = nil
                reading.editing = false
                reading.selection = nil
            }
            historyScroll.owner = chatToken
            historyScroll.reading = reading
        }
        openedTarget = client.state.serverConnectionTarget
        openedConversation = conversation
        if let uid = member?.uid {
            client.openPrivateUID = uid
            client.pokeQueue.removeAll { $0.uid == uid }
        }
        if activePage { activateChat() }
    }

    private func activateChat() {
        let snapshot = client.state
        guard reading == nil || reading?.owner == chatToken, activePage, available, openedConversation == conversation, let openedTarget, snapshot.serverConnectionTarget == openedTarget else { return }
        if let draftToken, client.chatDrafts.isOpen(draftToken, conversation: conversation) { return }
        let token = UUID()
        guard let saved = client.chatDrafts.open(conversation, token: token, snapshot: snapshot) else { return }
        reading?.opened = true
        draftToken = token
        marks = client.chatDrafts.mentions(token)
        text = saved
    }
    private var currentMember: Member? {
        guard let peer = client.state.onlineMember(uid: member?.uid), peer.id != client.state.ownClient else { return nil }
        return peer
    }
    private func currentDraft(_ token: UUID?) -> String? {
        guard let token, let openedTarget, reading == nil || reading?.owner == chatToken,
              client.chatDrafts.isOpen(token, conversation: conversation) else { return nil }
        return client.chatDrafts.saved(conversation, server: openedTarget)
    }

    private func send(draftToken: UUID?) {
        guard activePage, available, let openedTarget, openedTarget == client.state.serverConnectionTarget,
              let draftToken, let draft = currentDraft(draftToken) else { return }
        let value = draft.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !value.isEmpty else { return }
        guard value.utf8.count <= 8192 else { client.showError(.key("chat_message_too_long")); return }
        let sent: Bool
        if channel != nil {
            guard let live = client.state.channels.first(where: { $0.conversation == conversation }) else { return }
            let selections = client.chatDrafts.mentions(draftToken)
            sent = client.sendChannelMessage(selections.isEmpty ? value : draft, channel: live, target: openedTarget, mentions: selections)
        } else {
            sent = currentMember.map { client.sendPrivateMessage(value, member: $0, target: openedTarget) } ?? false
        }
        if sent {
            client.chatDrafts.edit("", token: draftToken)
            marks = []
            mentionCursor = nil
            text = ""
        }
    }
    @ViewBuilder private func messageRow(_ message: ChatMessage, first: Bool, last: Bool, width: CGFloat) -> some View {
        if message.kind == "poke" {
            VStack(spacing: 4) {
                HStack(spacing: 5) {
                    AppIcon(name: "poke", size: 16).accessibilityHidden(true)
                    Text(L10n.format(message.own ? "poke_sent" : "poke_received", message.own ? message.targetName : message.senderName))
                }
                if !message.text.isEmpty { Text(verbatim: message.text) }
            }.font(.footnote).foregroundStyle(palette.muted).multilineTextAlignment(.center)
                .frame(maxWidth: .infinity)
        } else {
            let sender = client.state.onlineMember(uid: message.senderUid)
            HStack(alignment: .bottom, spacing: 8) {
                if message.own { Spacer(minLength: 38) }
                else {
                    Avatar(name: message.senderName, path: sender?.avatarPath ?? message.avatarPath, speaking: sender?.speaking ?? false, size: 30, member: sender)
                        .opacity(last ? 1 : 0)
                        .accessibilityHidden(showsSenderName || !last)
                }
                VStack(alignment: message.own ? .trailing : .leading, spacing: 4) {
                    if showsSenderName && !message.own && first {
                        Text(message.senderName).font(.caption).foregroundStyle(palette.muted).accessibilityLabel(sender?.accessibilityLabel ?? message.senderName)
                    }
                    ChatMessageBody(message: message, width: width)
                        .background(message.own ? palette.fill : palette.card)
                        .clipShape(RoundedRectangle(cornerRadius: palette.cardRadius))
                    if message.own && (message.status == .pending || message.status == .failed) {
                        HStack(spacing: 4) {
                            if message.status == .pending { ProgressView().scaleEffect(0.65) }
                            if message.status == .failed {
                                let error = message.error
                                AppIcon(name: "error", scaledSize: 12, relativeTo: .caption2).foregroundStyle(palette.original ? .red : palette.disconnect)
                                Text(error.map { L10n.coreError($0, detail: "") } ?? L10n.string("chat_send_failed")).foregroundStyle(palette.original ? .red : palette.disconnect)
                            }
                        }.font(.caption2)
                    }
                }
                if message.own {
                    Avatar(name: message.senderName, path: sender?.avatarPath ?? message.avatarPath, speaking: sender?.speaking ?? false, size: 30, member: sender)
                        .opacity(last ? 1 : 0).accessibilityHidden(!last)
                }
                else { Spacer(minLength: 38) }
            }
        }
    }
}

private extension View {
    @ViewBuilder func chatKeyboardDismissal() -> some View {
        if #available(iOS 16, *) {
            self.scrollDismissesKeyboard(.interactively)
        } else {
            self
        }
    }
}

// Only live lazy rows have probes. Keep neither the history nor a view hierarchy here.
private struct ChatRowProbe: UIViewRepresentable {
    final class Row: UIView { var id = "" }
    let id: String
    let history: ChatHistoryScroll
    func makeUIView(context: Context) -> Row {
        let row = Row()
        history.rows.add(row)
        return row
    }
    func updateUIView(_ view: Row, context: Context) { view.id = id }
}

private final class ChatHistoryScroll {
    struct Report: Equatable {
        let visible: Bool
        let end: Bool
        let lastUnread: String?
    }
    weak var reading: ChannelReading?
    var owner: UUID?
    var report: Report?
    struct Anchor {
        let id: String
        let fraction: CGFloat
    }

    let rows = NSHashTable<ChatRowProbe.Row>.weakObjects()
    var anchor: Anchor?
    var follow = true
    var size: CGSize = .zero
    var category: ContentSizeCategory?

    func capture(height: CGFloat, end: Bool) {
        guard let scroll, height > 0 else { return }
        let top = scroll.contentOffset.y + scroll.adjustedContentInset.top
        var first: (String, CGRect)?
        for row in rows.allObjects where row.window != nil && row.isDescendant(of: scroll) {
            let frame = row.convert(row.bounds, to: scroll)
            if frame.height > 0 && frame.maxY > top && frame.minY < top + height &&
                frame.minY < (first?.1.minY ?? .infinity) { first = (row.id, frame) }
        }
        guard let (id, frame) = first else { return }
        follow = end
        anchor = Anchor(id: id, fraction: max(0, (top - frame.minY) / frame.height))
        guard reading?.owner == owner else { return }
        reading?.anchor = anchor.map { ($0.id, $0.fraction) }
        reading?.follow = follow
    }

    func align(_ anchor: Anchor, in scroll: UIScrollView) {
        guard let row = rows.allObjects.first(where: { $0.id == anchor.id && $0.isDescendant(of: scroll) }) else { return }
        let rect = row.convert(row.bounds, to: scroll)
        let inset = scroll.adjustedContentInset
        let desired = rect.minY + anchor.fraction * rect.height - inset.top
        let bottom = scroll.contentSize.height - scroll.bounds.height + inset.bottom
        scroll.setContentOffset(CGPoint(x: 0, y: max(-inset.top, min(desired, bottom))), animated: false)
    }

    func tailVisible(_ id: String, height: CGFloat) -> Bool {
        guard let scroll, let row = rows.allObjects.first(where: { $0.id == id && $0.isDescendant(of: scroll) }),
              let window = row.window, row.bounds.height > 0, scroll.contentSize.height > 0 else { return false }
        // A resizing window may clip the bottom of a row that is still inside the scroll view.
        let frame = row.convert(row.bounds, to: window)
        guard window.bounds.intersects(frame), frame.maxY <= window.bounds.maxY + 1 else { return false }
        let top = scroll.contentOffset.y + scroll.adjustedContentInset.top
        let bottom = row.convert(row.bounds, to: scroll).maxY
        return bottom > top && bottom <= top + height + 1 && isAtBottom(visibleHeight: height)
    }
    var observation: NSKeyValueObservation?
    var atEnd = true
    weak var scroll: UIScrollView?
    var transitioning: Bool {
        // The navigation controller can be nested inside the root hosting controller.
        var responder: UIResponder? = scroll
        while let current = responder {
            if let controller = current as? UIViewController, controller.transitionCoordinator != nil { return true }
            responder = current.next
        }
        return false
    }
    var busy: Bool {
        guard let scroll else { return false }
        return scroll.isTracking || scroll.isDragging || scroll.isDecelerating
    }
    func isAtBottom(visibleHeight: CGFloat) -> Bool {
        guard let scroll else { return false }
        // Pulling down or dismissing the keyboard can temporarily move even a
        // one-row history below its origin. That is not a scroll into history.
        if scroll.contentSize.height <= visibleHeight + 1 { return true }
        // The final 14 pt of outer padding need not be visible to read the last row.
        let visibleBottom = scroll.contentOffset.y + scroll.adjustedContentInset.top + visibleHeight
        return visibleBottom >= scroll.contentSize.height - 14 - 1
    }
}

// Resolve only the enclosing history, never the text view or a navigation scroll view.
private struct ChatHistoryProbe: UIViewRepresentable {
    let history: ChatHistoryScroll
    @Binding var bounceHeight: CGFloat?
    let interaction: () -> Void
    let onDownwardDrag: () -> Void
    let visibility: (Bool) -> Void
    func makeUIView(context: Context) -> Probe { Probe() }
    func updateUIView(_ view: Probe, context: Context) {
        view.bounceHeight = $bounceHeight
        view.interaction = interaction
        view.onDownwardDrag = onDownwardDrag
        view.visibility = visibility
        view.history = history
    }

    final class Probe: UIView {
        var bounceHeight: Binding<CGFloat?>?
        var interaction: (() -> Void)?
        var onDownwardDrag: (() -> Void)?
        private weak var pan: UIPanGestureRecognizer? {
            didSet {
                oldValue?.removeTarget(self, action: #selector(handlePan(_:)))
                pan?.addTarget(self, action: #selector(handlePan(_:)))
            }
        }
        @objc private func handlePan(_ gesture: UIPanGestureRecognizer) {
            // Observe the scroll view's own drag once, before any viewport changes.
            guard gesture.state == .began, gesture.numberOfTouches == 1 else { return }
            interaction?()
            let velocity = gesture.velocity(in: window)
            if velocity.y > abs(velocity.x) { onDownwardDrag?() }
        }

        var visibility: ((Bool) -> Void)?
        weak var history: ChatHistoryScroll? { didSet { attach() } }
        override func didMoveToWindow() {
            super.didMoveToWindow()
            attach()
        }
        private func attach() {
            guard window != nil else { pan = nil; return }
            var parent = superview
            while let view = parent {
                if let scroll = view as? UIScrollView {
                    if pan !== scroll.panGestureRecognizer { pan = scroll.panGestureRecognizer }
                    if history?.scroll === scroll, history?.observation != nil { return }
                    history?.scroll = scroll
                    history?.observation = scroll.observe(\.contentOffset) { [weak self] _, _ in
                        DispatchQueue.main.async {
                            guard let self, self.window != nil, let history = self.history,
                                  let view = history.scroll, self.isDescendant(of: view) else { return }
                            let insets = view.adjustedContentInset
                            let height = max(0, view.bounds.height - insets.top - insets.bottom)
                            if let bounce = self.bounceHeight {
                                if view.contentOffset.y < -insets.top && history.busy {
                                    if bounce.wrappedValue == nil { bounce.wrappedValue = height }
                                } else if bounce.wrappedValue != nil {
                                    bounce.wrappedValue = nil
                                }
                            }
                            let end = history.isAtBottom(visibleHeight: height)
                            // Animated scrolling can continue without a pan. Keep the
                            // first visible row as the anchor, excluding offsets during reflow.
                            let readingHistory = !end && !history.follow && history.report?.visible == true &&
                                abs(history.size.width - view.bounds.width) < 1 &&
                                abs(history.size.height - height) < 1
                            if height > 0 && (history.busy || readingHistory) {
                                history.capture(height: height, end: end)
                            }
                            if end != history.atEnd {
                                history.atEnd = end
                                self.visibility?(end)
                            }
                        }
                    }
                    scroll.alwaysBounceVertical = true
                    if #unavailable(iOS 16) { scroll.keyboardDismissMode = .interactive }
                    return
                }
                parent = view.superview
            }
        }
    }
}

private final class MentionInput {
    weak var view: UITextView?
}

private struct ChatComposer: View {
    @Environment(\.phoneLandscape) private var landscape
    @Environment(\.appPalette) private var palette
    let placeholder: String
    @Binding var text: String
    let currentDraft: () -> String?
    let onFocus: () -> Void
    var reading: ChannelReading?
    let owner: UUID?
    let mentionInput: MentionInput?
    let marks: [DraftMention]
    @Binding var cursor: Int?
    @ScaledMetric(relativeTo: .body) private var fontSize = 17.0
    @State private var height: CGFloat = 34

    var body: some View {
        let minimum: CGFloat = palette.glass ? 44 : 34
        let insets = palette.glass ? UIEdgeInsets(top: 11, left: 15, bottom: 11, right: 7)
                                   : UIEdgeInsets(top: 6, left: 7, bottom: 6, right: 7)
        GeometryReader { geometry in
            // Move the extra padding outside the scrollable text. UIKit can then
            // keep the whole caret visible in a two-line field, including at the end.
            // The insertion caret can extend past the first and last line fragments.
            let margin = landscape ? min(insets.top - 1.5, max(0, (geometry.size.height - 44) / 2)) : 0
            ChatTextInput(lineLimit: landscape ? 2 : 6, reading: reading, owner: owner, mentionInput: mentionInput,
                          marks: marks, cursor: $cursor, onFocus: onFocus, currentDraft: currentDraft,
                          text: $text, height: $height, placeholder: placeholder, fontSize: fontSize,
                          insets: insets, margin: margin)
                .frame(width: geometry.size.width, height: geometry.size.height - margin * 2)
                .padding(.vertical, margin)
        }
        .frame(minHeight: minimum, idealHeight: max(minimum, height), maxHeight: max(minimum, height))
        .overlay(alignment: .topLeading) {
            if text.isEmpty {
                Text(placeholder).font(.system(size: fontSize)).foregroundStyle(palette.placeholder)
                    .lineLimit(1).padding(.leading, insets.left).padding(.trailing, insets.right).padding(.top, insets.top)
                    .allowsHitTesting(false).accessibilityHidden(true)
            }
        }
        .background {
            if !palette.glass { RoundedRectangle(cornerRadius: palette.inputRadius).fill(palette.input) }
        }
    }
}

private struct ChatTextInput: UIViewRepresentable {
    let lineLimit: Int
    var reading: ChannelReading?
    let owner: UUID?
    let mentionInput: MentionInput?
    let marks: [DraftMention]
    @Binding var cursor: Int?
    let onFocus: () -> Void
    let currentDraft: () -> String?
    @Environment(\.appPalette) private var palette
    @Binding var text: String
    @Binding var height: CGFloat
    let placeholder: String
    let fontSize: CGFloat
    let insets: UIEdgeInsets
    let margin: CGFloat

    func makeCoordinator() -> Coordinator { Coordinator() }

    func makeUIView(context: Context) -> Input {
        let storage = NSTextStorage()
        let layout = NSLayoutManager()
        let container = NSTextContainer(size: CGSize(width: 0, height: CGFloat.greatestFiniteMagnitude))
        storage.addLayoutManager(layout)
        layout.addTextContainer(container)
        let input = Input(frame: .zero, textContainer: container)
        input.delegate = context.coordinator
        input.backgroundColor = .clear
        input.textContainerInset = insets
        input.textContainer.lineFragmentPadding = 0
        input.textContainer.widthTracksTextView = true
        input.returnKeyType = .default
        input.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        return input
    }

    func updateUIView(_ input: Input, context: Context) {
        context.coordinator.onFocus = onFocus
        context.coordinator.text = $text
        input.accessibilityLabel = placeholder
        input.lineLimit = lineLimit
        input.verticalInsets = insets.top + insets.bottom
        var inner = insets
        inner.top -= margin
        inner.bottom -= margin
        if input.textContainerInset != inner { input.textContainerInset = inner }
        // Reassigning even the same color invalidates TextKit's line layout
        // and can reset the scroll position while the caret is moving.
        let foreground = UIColor(palette.text)
        if marks.isEmpty && input.textColor != foreground { input.textColor = foreground }
        input.tintColor = UIColor(palette.accent)
        let font = UIFont.systemFont(ofSize: fontSize)
        if input.font != font { input.font = font }
        let coordinator = context.coordinator
        let attached = owner != nil && coordinator.owner != owner
        coordinator.owner = owner
        coordinator.reading = reading
        // A render captured before the last keystroke can arrive between two
        // UIKit edits. The registered draft already contains the newest text.
        let content = currentDraft() ?? text
        if input.text != content { input.text = content }
        if let mentionInput {
            mentionInput.view = input
            coordinator.cursor = $cursor
            coordinator.marks = marks
            input.updateMentionColors(marks, foreground: foreground, highlight: UIColor(palette.selectionMark))
        }
        // Wait for draft registration. A delayed restore from the outgoing
        // host must never steal focus or write into the next conversation.
        if attached, let owner, let reading, reading.owner == owner, reading.editing {
            DispatchQueue.main.async { [weak input, weak coordinator] in
                guard let input, input.window != nil, coordinator?.owner == owner,
                      reading.owner == owner, reading.editing else { return }
                if let range = reading.selection, NSMaxRange(range) <= input.text.utf16.count {
                    input.selectedRange = range
                }
                input.becomeFirstResponder()
            }
        }
        input.onHeight = { measured in
            if height != measured { height = measured }
        }
        input.setNeedsLayout()
    }

    static func dismantleUIView(_ input: Input, coordinator: Coordinator) {
        coordinator.owner = nil
        input.delegate = nil
        input.onHeight = nil
    }

    final class Coordinator: NSObject, UITextViewDelegate {
        var text: Binding<String>?
        var cursor: Binding<Int?>?
        var marks: [DraftMention] = []
        private func updateCursor(_ input: UITextView) {
            guard cursor != nil else { return }
            DispatchQueue.main.async { [weak self, weak input] in
                guard let self, let input, self.ownsEditor else { return }
                self.cursor?.wrappedValue = input.isFirstResponder && input.selectedRange.length == 0 &&
                    input.markedTextRange == nil ? input.selectedRange.location : nil
            }
        }

        func textView(_ input: UITextView, shouldChangeTextIn range: NSRange, replacementText text: String) -> Bool {
            guard ownsEditor, text.isEmpty, input.markedTextRange == nil, input.selectedRange.length == 0,
                  let mark = marks.first(where: { NSMaxRange($0.range) == NSMaxRange(range) && range.location >= $0.range.location }),
                  NSMaxRange(mark.range) <= input.textStorage.length else { return true }
            input.textStorage.replaceCharacters(in: mark.range, with: "")
            input.selectedRange = NSRange(location: mark.range.location, length: 0)
            textViewDidChange(input)
            return false
        }

        var onFocus: (() -> Void)?
        weak var reading: ChannelReading?
        var owner: UUID?
        private var ownsEditor: Bool { owner != nil && (reading == nil || reading?.owner == owner) }
        func textViewDidBeginEditing(_ textView: UITextView) {
            guard ownsEditor else { return }
            reading?.editing = true
            updateCursor(textView)
            onFocus?()
        }
        func textViewDidEndEditing(_ textView: UITextView) { if ownsEditor { reading?.editing = false; updateCursor(textView) } }
        func textViewDidChangeSelection(_ textView: UITextView) {
            updateCursor(textView)
            if ownsEditor && textView.isFirstResponder { reading?.selection = textView.selectedRange }
        }
        func textViewDidChange(_ textView: UITextView) {
            guard ownsEditor else { return }
            text?.wrappedValue = textView.text
            updateCursor(textView)
            (textView as? Input)?.didEdit()
        }
    }

    final class Input: UITextView {
        var onHeight: ((CGFloat) -> Void)?
        var lineLimit = 6
        var verticalInsets: CGFloat = 0
        private var measuredHeight: CGFloat = 34
        private var coloredMentions = false
        private var revealCaret = false

        // An animated UITextView resize restores the original scroll offset at
        // completion, even after more typing. Let the surrounding bar animate.
        override var frame: CGRect {
            get { super.frame }
            set {
                if lineLimit == 2, isFirstResponder, newValue.size != super.frame.size,
                   UIView.inheritedAnimationDuration > 0 {
                    UIView.performWithoutAnimation { super.frame = newValue }
                } else {
                    super.frame = newValue
                }
            }
        }

        func updateMentionColors(_ marks: [DraftMention], foreground: UIColor, highlight: UIColor) {
            guard markedTextRange == nil, coloredMentions || !marks.isEmpty else { return }
            coloredMentions = !marks.isEmpty
            // Draft ranges are sorted UTF-16 offsets. Only restyle runs that
            // changed so typing after a mention doesn't reflow the entire draft.
            func tint(_ range: NSRange, _ color: UIColor) {
                guard range.length > 0 else { return }
                var run = NSRange()
                let current = textStorage.attribute(.foregroundColor, at: range.location,
                                                    longestEffectiveRange: &run, in: range) as? UIColor
                if run != range || current != color {
                    textStorage.addAttribute(.foregroundColor, value: color, range: range)
                }
            }
            textStorage.beginEditing()
            var start = 0
            for mark in marks where mark.range.location >= start && NSMaxRange(mark.range) <= textStorage.length {
                tint(NSRange(location: start, length: mark.range.location - start), foreground)
                tint(mark.range, highlight)
                start = NSMaxRange(mark.range)
            }
            tint(NSRange(location: start, length: textStorage.length - start), foreground)
            textStorage.endEditing()
        }

        func didEdit() {
            reportHeight()
            guard lineLimit == 2 else { return }
            revealCaret = true
            setNeedsLayout()
        }

        override func layoutSubviews() {
            super.layoutSubviews()
            reportHeight()
            guard revealCaret else { return }
            revealCaret = false
            guard lineLimit == 2, isFirstResponder, !isTracking, !isDecelerating,
                  markedTextRange == nil, let selection = selectedTextRange, selection.isEmpty else { return }
            // A paste or rapid returns may have scrolled against the previous bounds.
            let caret = caretRect(for: selection.end)
            guard caret.minY < bounds.minY || caret.maxY > bounds.maxY else { return }
            let y = caret.minY < bounds.minY ? caret.minY : caret.maxY - bounds.height
            let limit = contentSize.height - bounds.height
            let offset = max(0, min(y, limit))
            if abs(offset - contentOffset.y) > 0.5 {
                setContentOffset(CGPoint(x: contentOffset.x, y: offset), animated: false)
            }
        }

        func reportHeight() {
            guard bounds.width > 0 else { return }
            let layout = layoutManager
            let limit = lineLimit
            var lines = 0
            var height: CGFloat = 0
            layout.enumerateLineFragments(forGlyphRange: NSRange(location: 0, length: layout.numberOfGlyphs)) { rect, _, _, _, stop in
                height = rect.maxY
                lines += 1
                stop.pointee = ObjCBool(lines == limit)
            }
            if lines < limit { height = max(height, layout.extraLineFragmentRect.maxY) }
            let measured = max(34, ceil(height + verticalInsets))
            guard measuredHeight != measured else { return }
            measuredHeight = measured
            DispatchQueue.main.async { [weak self] in
                guard let self, measured == self.measuredHeight else { return }
                self.onHeight?(measured)
            }
        }
    }
}

struct ProfileCard: View {
    @Environment(\.appPalette) private var palette
    let nickname: String
    let preview: UIImage?
    let subtitle: String
    let edit: () -> Void
    var body: some View {
        HStack(spacing: 14) {
            Group {
                if let preview { Image(uiImage: preview).resizable().scaledToFill() }
                else { AppIcon(name: "avatar-placeholder", size: 28).foregroundStyle(palette.muted) }
            }
            .frame(width: 64, height: 64).background(palette.selected).clipShape(Circle())
            .accessibilityLabel(L10n.string("avatar_preview"))
            Button(action: edit) {
                VStack(alignment: .leading, spacing: 4) {
                    HStack(spacing: 10) {
                        Text(nickname).font(.body.weight(.semibold)).lineLimit(1).truncationMode(.tail)
                        AppIcon(name: "pencil", size: 17).foregroundStyle(palette.accent).fixedSize().layoutPriority(1)
                    }
                    Text(subtitle).font(.footnote).foregroundStyle(palette.muted)
                }
                .frame(maxWidth: .infinity, minHeight: 64, alignment: .leading).contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(L10n.format("profile_edit_nickname", nickname))
            .accessibilityValue(subtitle)
            .accessibilityIdentifier("profile-nickname")
        }
        .padding(16).background(palette.card).clipShape(RoundedRectangle(cornerRadius: palette.cardRadius))
    }
}

struct NicknameEditor: View {
    @Environment(\.appPalette) private var palette
    @ObservedObject var client: Client
    @Environment(\.dismiss) private var dismiss
    @State private var draft: String
    @State private var submitted: UInt64?
    init(client: Client) {
        self.client = client
        _draft = State(initialValue: client.profile.nickname)
    }
    var body: some View {
        AppSheet(title: "profile_nickname_edit", onClose: { dismiss() }) {
            Form {
                Section {
                    TextField(L10n.string("nickname"), text: $draft)
                        .textInputAutocapitalization(.never).autocorrectionDisabled()
                        .accessibilityIdentifier("nickname-input")
                }
                Section {
                    if submitted != nil, let error = client.nicknameSaveError {
                        Text(error).foregroundStyle(palette.disconnect)
                    }
                    AppFormAction(title: "action_save", saving: client.nicknameSaving) {
                        submitted = client.saveNickname(draft)
                    }.accessibilityIdentifier("nickname-save")
                }
            }
        }
        .onChange(of: client.profile) { profile in
            if profile.requestId == submitted && !client.nicknameSaving && client.nicknameSaveError == nil { dismiss() }
        }
    }
}

struct ConnectView: View {
    @Environment(\.appPalette) private var palette
    @ObservedObject var client: Client
    var bookmark: Bookmark? = nil
    @State private var title = ""
    @State private var formError: Error?
    @State private var passwordLoaded = false
    @State private var submitted = false
    @Environment(\.dismiss) private var dismiss
    @State private var host = ""
    @State private var port = "9987"
    @State private var password = ""
    var body: some View {
        AppSheet(title: bookmark == nil ? "bookmark_add_server" : "bookmark_edit_server", onClose: { dismiss() }) {
            Form {
                Section(L10n.string("server_section")) {
                    TextField(L10n.string("bookmark_name_optional"), text: $title)
                    TextField(L10n.string("server_address"), text: $host).textInputAutocapitalization(.never).autocorrectionDisabled().keyboardType(.URL)
                    TextField(L10n.string("server_port"), text: $port).keyboardType(.numberPad)
                    SecureField(L10n.string("server_password_optional"), text: $password)
                        .textContentType(.oneTimeCode)
                        .autocorrectionDisabled()
                }
                Section {
                    if let error = formError {
                        Text(LocalizedNotice.source(of: error)?.text ?? error.localizedDescription).foregroundStyle(palette.disconnect)
                    }
                    AppFormAction(title: bookmark != nil || client.connected || client.busy ? "bookmark_save" : "action_save_and_connect",
                                  enabled: passwordLoaded && !submitted) {
                        guard passwordLoaded, !submitted else { return }
                        do {
                            let saved = try client.saveBookmark(id: bookmark?.id, title: title, host: host, port: port, password: password)
                            submitted = true
                            if bookmark == nil && !client.connected && !client.busy { client.connectBookmark(saved) }
                            dismiss()
                        } catch { formError = error }
                    }
                }
            }
        }.onAppear {
            guard !passwordLoaded, formError == nil else { return }
            let url = URLComponents(string: "ts://" + client.address)
            host = bookmark?.host ?? url?.host ?? ""; port = String(bookmark?.port ?? UInt16(url?.port ?? 9987))
            title = bookmark?.title ?? ""
            do { password = try bookmark.map { try client.bookmarkPassword($0) } ?? ""; passwordLoaded = true }
            catch { formError = error }
        }
    }
}

// Native NavigationView keeps the home scroll view alive, just as it does for chat.
enum SettingsPage { case language, about }

struct SettingsEntry: View {
    @Environment(\.appPalette) private var palette
    let title: String
    var value: String? = nil
    var selected = false
    var body: some View {
        HStack(spacing: 12) {
            if let value, #available(iOS 16, *) {
                ViewThatFits(in: .horizontal) {
                    HStack(spacing: 0) {
                        Text(title).fixedSize()
                        Spacer(minLength: 8)
                        Text(value).foregroundStyle(palette.muted).fixedSize()
                    }
                    VStack(alignment: .leading, spacing: 4) {
                        Text(title).fixedSize(horizontal: false, vertical: true)
                        Text(value).foregroundStyle(palette.muted).fixedSize(horizontal: false, vertical: true)
                    }.frame(maxWidth: .infinity, alignment: .leading)
                }
            } else {
                Text(title).fixedSize(horizontal: false, vertical: true).frame(maxWidth: .infinity, alignment: .leading)
                if let value { Text(value).foregroundStyle(palette.muted).fixedSize(horizontal: false, vertical: true) }
            }
            AppIcon(name: "chevron-right", scaledSize: 16, relativeTo: .caption).foregroundStyle(palette.muted).accessibilityHidden(true)
        }.frame(maxWidth: .infinity, minHeight: 56).padding(.horizontal, 16).padding(.vertical, 4)
            .contentShape(Rectangle()).background(selected ? palette.selected : palette.card)
            .clipShape(RoundedRectangle(cornerRadius: palette.cardRadius))
            .overlay {
                if selected {
                    RoundedRectangle(cornerRadius: palette.cardRadius).strokeBorder(palette.accent, lineWidth: 2)
                }
            }
    }
}

struct SettingsDetailPage: View {
    @Environment(\.settingsContext) private var settingsContext
    @Environment(\.appPalette) private var palette
    let page: SettingsPage
    @EnvironmentObject private var language: LanguageSettings
    @Environment(\.sizeCategory) private var sizeCategory
    static var installedVersion: String { Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "—" }
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                if page == .language {
                    VStack(spacing: 0) {
                        ForEach(AppLanguage.allCases) { option in
                            if option != AppLanguage.allCases.first { Divider().padding(.leading, 16) }
                            Button {
                                if language.select(option) { UISelectionFeedbackGenerator().selectionChanged() }
                            } label: {
                                HStack {
                                    Text(L10n.string(option.titleKey))
                                    Spacer()
                                    if language.selection == option { AppIcon(name: "checkmark", scaledSize: 20).foregroundStyle(palette.accent).accessibilityHidden(true) }
                                }.frame(maxWidth: .infinity, minHeight: 56).padding(.horizontal, 16).padding(.vertical, 4).contentShape(Rectangle())
                            }.buttonStyle(.plain)
                                .accessibilityValue(L10n.string(language.selection == option ? "selection_selected" : "selection_not_selected"))
                                .accessibilityAddTraits(language.selection == option ? .isSelected : [])
                        }
                    }.background(palette.card).clipShape(RoundedRectangle(cornerRadius: palette.cardRadius))
                } else {
                    VStack(alignment: .leading, spacing: 12) {
                        Text(L10n.string("about_project"))
                        Link("https://github.com/langstaffe/MobileSpeak", destination: URL(string: "https://github.com/langstaffe/MobileSpeak")!)
                            .font(.callout).fixedSize(horizontal: false, vertical: true).tint(palette.link)
                            .accessibilityHint(L10n.string("about_browser"))
                    }.padding(16).frame(maxWidth: .infinity, alignment: .leading).background(palette.card).clipShape(RoundedRectangle(cornerRadius: palette.cardRadius))
                    VStack(spacing: 0) {
                        ForEach(LegalDocument.allCases, id: \.self) { document in
                            if document != .privacy { Divider().padding(.leading, 16) }
                            SettingsLink(step: .document(document)) {
                                SettingsEntry(title: document.title)
                            }.buttonStyle(.plain)
                        }
                    }.background(palette.card).clipShape(RoundedRectangle(cornerRadius: palette.cardRadius))
                    Group {
                        if sizeCategory.isAccessibilityCategory {
                            VStack(alignment: .leading, spacing: 8) {
                                Text(L10n.string("about_version")).fixedSize(horizontal: false, vertical: true)
                                Text("v" + Self.installedVersion).foregroundStyle(palette.muted).frame(maxWidth: .infinity, alignment: .trailing)
                            }.padding(.vertical, 12)
                        } else {
                            HStack { Text(L10n.string("about_version")); Spacer(); Text("v" + Self.installedVersion).foregroundStyle(palette.muted) }
                        }
                    }
                        .frame(minHeight: 56).padding(.horizontal, 16).background(palette.card).clipShape(RoundedRectangle(cornerRadius: palette.cardRadius))
                }
            }.settingsContent()
        }.foregroundStyle(palette.text).background(palette.background.ignoresSafeArea())
            .navigationBarHidden(settingsContext?.tablet == true).navigationBarTitleDisplayMode(.inline)
            .navigationTitle(L10n.string(page == .language ? "settings_language" : "settings_about"))
    }
}

struct UserVolumesDrawer: View {
    @Environment(\.appPalette) private var palette
    @ObservedObject var client: Client
    var presentation: Snapshot? = nil
    var positions: PaneScrollPositions? = nil
    var short = false
    var embedded = false
    var onBack: () -> Void
    @State private var pinnedMembers: [Member]?
    @State private var dragging: Set<String> = []
    @ScaledMetric(relativeTo: .headline) private var titleSize: CGFloat = 17
    @ScaledMetric(relativeTo: .callout) private var actionSize: CGFloat = 14
    @ScaledMetric(relativeTo: .caption) private var chromeSize: CGFloat = 12
    private var snapshot: Snapshot { presentation ?? client.state }
    @ViewBuilder private var header: some View {
        if embedded {
            Text(snapshot.server ?? "").font(.headline).lineLimit(1)
                .frame(maxWidth: .infinity, alignment: .leading).padding(16)
        } else {
            drawerHeader
        }
        Divider().overlay(palette.border)
    }
    private var drawerHeader: some View {
        HStack(spacing: 4) {
            Button(action: onBack) {
                HStack(spacing: 2) { AppIcon(name: "chevron-right", size: 18).scaleEffect(x: -1, y: 1); Text(L10n.string("action_back")) }
                    .frame(minWidth: 64, minHeight: 44).foregroundStyle(palette.accent)
            }.accessibilityIdentifier("volumes-back")
            VStack(spacing: 2) {
                Text(L10n.string("volume_title")).font(.system(size: min(titleSize, 22), weight: .semibold))
                Text(snapshot.server ?? "").font(.system(size: min(chromeSize, 16))).foregroundStyle(palette.muted).lineLimit(1)
            }.frame(maxWidth: .infinity)
            Color.clear.frame(width: 64, height: 44).accessibilityHidden(true)
        }.font(.system(size: min(actionSize, 20))).padding(.horizontal, 8)
    }
    var body: some View {
        VStack(spacing: 0) {
            if !short { header }
            ScrollView {
                if short { header }
                // Preserve the core's member order. Keep even departed rows in place until the last drag ends.
                let live = snapshot.clients.filter { $0.id != snapshot.ownClient }
                let members = pinnedMembers ?? live
                let online = pinnedMembers == nil ? nil : Set(live.map(\.volumeRowId))
                LazyVStack(spacing: 0) {
                    if members.isEmpty { Text(L10n.string("volume_empty")).foregroundStyle(palette.muted).padding(24) }
                    ForEach(members, id: \.volumeRowId) { member in
                        UserVolumeRow(client: client, server: snapshot.serverId ?? "", member: member,
                                      online: online?.contains(member.volumeRowId) ?? true) { active in
                            if active {
                                if dragging.isEmpty { pinnedMembers = members }
                                dragging.insert(member.volumeRowId)
                            } else {
                                dragging.remove(member.volumeRowId)
                                if dragging.isEmpty { pinnedMembers = nil }
                            }
                        }
                    }
                }
                .padding(.top, members.isEmpty ? 0 : 12)
                // Only the displayed rows count. A pending refresh must not replace an active slider.
                .modifier(ShrinkingList(count: members.count, paused: !dragging.isEmpty))
                .background {
                    if let positions { PaneScrollAnchor(positions: positions, key: "volumes") }
                }
            }.accessibilityIdentifier("user-volumes-list")
        }.accessibilityIdentifier("user-volumes-page")
            .onChange(of: snapshot.serverConnectionTarget) { _ in
                dragging.removeAll()
                pinnedMembers = nil
            }
    }
}
private struct UserVolumeRow: View {
    @Environment(\.appPalette) private var palette
    @ObservedObject var client: Client
    let server: String
    let member: Member
    let online: Bool
    let onEditing: (Bool) -> Void
    @State private var value: Double
    @State private var editing = false
    init(client: Client, server: String, member: Member, online: Bool, onEditing: @escaping (Bool) -> Void) {
        self.client = client; self.server = server; self.member = member
        self.online = online; self.onEditing = onEditing
        _value = State(initialValue: Double(member.volumePercent ?? 100))
    }
    var body: some View {
        VStack(spacing: 2) {
            HStack(spacing: 12) {
                Avatar(name: member.name, path: member.avatarPath, speaking: member.speaking, member: member).accessibilityHidden(true)
                Text(member.name).lineLimit(1).frame(maxWidth: .infinity, alignment: .leading).accessibilityLabel(member.accessibilityLabel)
                Text(L10n.percent(value)).foregroundStyle(palette.muted).monospacedDigit().fixedSize()
            }
            Slider(value: Binding(get: { value }, set: { next in
                guard online else { return }
                value = next
                client.setUserVolume(server: server, member: member, percent: Int(next))
            }), in: 0...300, step: 1, onEditingChanged: { active in
                editing = active
                onEditing(active)
                if !active && online {
                    client.setUserVolume(server: server, member: member, percent: Int(value))
                    let current = client.state.clients.first { $0.volumeRowId == member.volumeRowId }
                    value = Double(current?.volumePercent ?? 100)
                }
            }).frame(minHeight: 48).disabled(!client.connected || member.volumeToken == nil || (!online && !editing))
                .accessibilityLabel(L10n.format("volume_accessibility", member.name))
                .accessibilityValue(L10n.percent(value))
                .accessibilityIdentifier("user-volume-\(member.id)")
        }.padding(.horizontal, 16).padding(.vertical, 4)
            .opacity(online ? 1 : 0.4)
            .accessibilityHidden(!online)
            .onDisappear {
                if editing { editing = false; onEditing(false) }
            }
            .onChange(of: member.volumePercent) { percent in if !editing { value = Double(percent ?? 100) } }
    }
}

private extension View {
    @ViewBuilder func memberAction(_ title: String, enabled: Bool, perform: @escaping () -> Void) -> some View {
        if enabled { accessibilityAction(named: Text(title), perform) }
        else { self }
    }
}

// LazyVStack can leave the old offset past the end after rows disappear, even on a hidden tab.
private struct ShrinkingList: ViewModifier {
    // Keep the stack identity distinct from the numeric channel IDs used by scrollTo.
    private struct StackID: Hashable { let generation: Int }
    let count: Int
    var paused = false
    @State private var generation = 0

    func body(content: Content) -> some View {
        content.id(StackID(generation: generation))
            .background(LazyListScrollBounds(count: count, paused: paused, generation: generation) {
                generation += 1
            }.allowsHitTesting(false))
    }
}

private struct LazyListScrollBounds: UIViewRepresentable {
    let count: Int
    let paused: Bool
    let generation: Int
    let refresh: () -> Void

    final class Observer: UIView {
        var refresh: (() -> Void)?
        var count = 0
        var paused = false
        var generation = 0
        var wasScrolled = false
        private var laidOutCount = 0
        private var laidOutGeneration = 0
        private var correcting = false

        var scrollView: UIScrollView? {
            var ancestor = superview
            while let view = ancestor, !(view is UIScrollView) { ancestor = view.superview }
            return ancestor as? UIScrollView
        }

        override func layoutSubviews() {
            super.layoutSubviews()
            guard !paused else { return }
            // Replacing estimated heights with measured ones can nudge the offset again.
            let refreshed = generation != laidOutGeneration && count == laidOutCount
            defer {
                laidOutCount = count
                laidOutGeneration = generation
            }
            if count != laidOutCount { correcting = false }
            guard count < laidOutCount || correcting || refreshed else { return }
            // Lazy stacks can refine their height over several layouts. Read the scroll
            // bounds after the parent commits each new content size.
            DispatchQueue.main.async { [weak self, count, generation] in
                guard let self, !self.paused, self.count == count, self.generation == generation else { return }
                self.clampOffset(allowRefresh: !refreshed)
            }
        }

        private func clampOffset(allowRefresh: Bool) {
            guard let scroll = scrollView, scroll.bounds.height > 0 else { return }
            let insets = scroll.adjustedContentInset
            let bottom = max(-insets.top, scroll.contentSize.height - scroll.bounds.height + insets.bottom)
            // UIKit may already have reset the offset while the lazy stack still
            // has no rows mounted. Only refresh a previously scrolled stack that now fits.
            let pastEnd = scroll.contentOffset.y > bottom
            if allowRefresh && (wasScrolled || correcting || pastEnd) && bottom == -insets.top { refresh?() }
            wasScrolled = false
            correcting = pastEnd && bottom > -insets.top
            if pastEnd {
                scroll.setContentOffset(CGPoint(x: scroll.contentOffset.x, y: bottom), animated: false)
            }
        }
    }

    func makeUIView(context: Context) -> Observer { Observer() }

    func updateUIView(_ view: Observer, context: Context) {
        view.refresh = refresh
        guard count != view.count || paused != view.paused || generation != view.generation else { return }
        if count != view.count, let scroll = view.scrollView {
            view.wasScrolled = count < view.count && scroll.contentOffset.y > -scroll.adjustedContentInset.top
        }
        view.paused = paused
        view.generation = generation
        view.count = count
        view.setNeedsLayout()
    }
}

private struct MemberActions: ViewModifier {
    @ObservedObject var client: Client
    let member: Member
    @Binding var report: MemberTarget?
    var inChannelSheet = false
    var sourceChannel: String?

    func body(content: Content) -> some View {
        if let connection = client.state.serverConnectionTarget, member.id != client.state.ownClient {
            let blocked = client.isBlocked(member.uid)
            let items = MemberContextMenu.Items(connection: connection, sourceChannel: sourceChannel, id: member.id, uid: member.uid,
                token: member.volumeToken, databaseID: member.databaseId, blocked: blocked,
                canBlock: member.conversation != nil && member.volumeToken != nil,
                sendingPoke: client.pokeCompletion != nil,
                blockTitle: L10n.string(blocked ? "member_unblock" : "member_block"),
                reportTitle: L10n.string("member_report"))
            let menu = MemberContextMenu(items: items, inChannelSheet: inChannelSheet) { action in
                let target = MemberTarget(connection: connection, member: member, sourceChannel: sourceChannel)
                guard items.token != nil, let live = target.liveMember(in: client.state) else { return }
                switch action {
                case .toggle:
                    guard let uid = live.uid, client.isBlocked(uid) == blocked else { return }
                    if blocked { client.unblock(server: connection.serverId, uid: uid) }
                    else { client.block(target) }
                case .poke: client.promptPoke(target) {}
                case .report: report = target
                }
            }
            content.overlay(menu.accessibilityHidden(true))
                .memberAction(L10n.string("poke"), enabled: items.canPoke) { menu.select(.poke) }
                .memberAction(items.blockTitle, enabled: items.canBlock) { menu.select(.toggle) }
                .memberAction(items.reportTitle, enabled: items.canReport) { menu.select(.report) }
        } else { content }
    }
}

// Build actions only when a long press succeeds. Replacing a visible context
// menu on each network or speaking update replays its text animation.
private struct MemberContextMenu: UIViewRepresentable {
    @Environment(\.appPalette) private var palette
    enum Action { case poke, toggle, report }
    struct Items: Equatable {
        let connection: ServerConnectionTarget
        let sourceChannel: String?
        let id: UInt64
        let uid: String?
        let token: String?
        let databaseID: UInt64?
        let blocked: Bool
        let canBlock: Bool
        let sendingPoke: Bool
        var canPoke: Bool { canBlock && !blocked && !sendingPoke }
        let blockTitle, reportTitle: String
        var canReport: Bool { token != nil && (databaseID ?? 0) > 0 }
    }

    let items: Items
    let inChannelSheet: Bool
    let select: (Action) -> Void

    func makeCoordinator() -> Coordinator { Coordinator(self) }
    func makeUIView(context: Context) -> UIView {
        let view = UIView()
        view.addInteraction(context.coordinator.interaction)
        return view
    }
    func updateUIView(_ view: UIView, context: Context) {
        let coordinator = context.coordinator
        if coordinator.menu.items != items { coordinator.interaction.dismissMenu() }
        coordinator.menu = self
    }
    static func dismantleUIView(_ view: UIView, coordinator: Coordinator) {
        coordinator.interaction.dismissMenu()
        view.removeInteraction(coordinator.interaction)
    }

    @MainActor final class Coordinator: NSObject, UIContextMenuInteractionDelegate {
        var menu: MemberContextMenu
        lazy var interaction = UIContextMenuInteraction(delegate: self)
        init(_ menu: MemberContextMenu) { self.menu = menu }

        // The SwiftUI row stays visible under this transparent interaction.
        // Lift just the highlight so the avatar and text are drawn only once.
        func contextMenuInteraction(_ interaction: UIContextMenuInteraction,
                                    previewForHighlightingMenuWithConfiguration configuration: UIContextMenuConfiguration) -> UITargetedPreview? {
            guard let view = interaction.view else { return nil }
            let parameters = UIPreviewParameters()
            parameters.backgroundColor = UIColor.label.withAlphaComponent(0.06)
            // Match the lifted menu outline from the first frame of the press.
            parameters.visiblePath = UIBezierPath(roundedRect: view.bounds, cornerRadius: 14)
            // The sheet's scroll view clips UIKit's lift shadow into a rectangle.
            if menu.inChannelSheet { parameters.shadowPath = UIBezierPath() }
            return UITargetedPreview(view: view, parameters: parameters)
        }

        func contextMenuInteraction(_ interaction: UIContextMenuInteraction,
                                    configurationForMenuAtLocation location: CGPoint) -> UIContextMenuConfiguration? {
            let items = menu.items
            let palette = menu.palette
            func action(_ kind: Action, _ title: String, _ enabled: Bool) -> UIAction {
                let toggle = kind == .toggle
                let icon = kind == .poke ? "poke" : toggle ? (items.blocked ? "member-unblock" : "member-block") : "member-report"
                return AppMenu.action(title, icon: icon, enabled: enabled, destructive: toggle,
                                      palette: palette, tint: toggle ? nil : UIColor(kind == .poke ? palette.text : palette.warning)) { [weak self] in
                    guard let self, self.menu.items == items else { return }
                    self.menu.select(kind)
                }
            }
            let actions = [action(.poke, L10n.string("poke"), items.canPoke),
                           action(.toggle, items.blockTitle, items.canBlock),
                           action(.report, items.reportTitle, items.canReport)]
            return UIContextMenuConfiguration(identifier: nil, previewProvider: nil) { _ in
                UIMenu(children: actions)
            }
        }
    }
}

private struct ReportForm: View {
    @Environment(\.appPalette) private var palette
    @ObservedObject var client: Client
    let target: MemberTarget
    @Environment(\.dismiss) private var dismiss
    @State private var reason = ""
    @State private var submitting = false
    @State private var error: String?
    private var result: ReportResult? {
        client.reportResult?.request == target.id.uuidString ? client.reportResult : nil
    }
    var body: some View {
        AppSheet(title: "member_report", saving: submitting && result == nil,
                 closeLabel: result == nil ? "action_cancel" : "action_close", onClose: { dismiss() }) {
            Form {
                Section {
                    Text(target.member.name).font(.headline)
                    Text(L10n.string("report_admin")).foregroundStyle(palette.muted)
                    if let result {
                        let key: String = switch result.status {
                        case "sent": "report_sent"
                        case "permission": "report_denied"
                        case "timeout", "unconfirmed": "report_timeout"
                        case "changed": "error_user_connection_changed"
                        case "send", "busy": "error_operation_submit"
                        default: "report_failed"
                        }
                        Text(L10n.string(key))
                        if result.status == "rejected", let detail = result.detail {
                            Text(detail == "DatabaseDuplicateEntry" ? L10n.string("report_duplicate") : detail)
                                .foregroundStyle(palette.muted)
                        }
                    } else {
                        Text(L10n.string("report_reason"))
                        TextEditor(text: $reason).frame(minHeight: 120).disabled(submitting)
                            .accessibilityLabel(L10n.string("report_reason"))
                    }
                }
                if result == nil {
                    Section {
                        if let error { Text(error).foregroundStyle(palette.disconnect) }
                        AppFormAction(title: "action_send",
                                      enabled: !reason.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty &&
                                          !reason.utf8.contains(0) && reason.utf8.count <= 8192 && target.matches(client.state),
                                      saving: submitting) {
                            guard !submitting else { return }
                            do { try client.report(target, reason: reason); submitting = true }
                            catch { self.error = error.localizedDescription }
                        }
                    }
                }
            }
        }
        .onChange(of: client.state.serverConnectionTarget) { if $0 != target.connection { dismiss() } }
        .onChange(of: target.matches(client.state)) { if !$0 && !submitting { dismiss() } }
    }
}

private struct BlockedMembers: View {
    @Environment(\.settingsContext) private var settingsContext
    @Environment(\.appPalette) private var palette
    @ObservedObject var client: Client
    var body: some View {
        ScrollView {
            LazyVStack(spacing: 12) {
                if client.blocked.isEmpty { Text(L10n.string("blocked_empty")).foregroundStyle(palette.muted) }
                ForEach(client.blocked, id: \.self) { entry in
                    let online = client.state.serverId == entry.server ? client.state.onlineMember(uid: entry.uid) : nil
                    HStack(spacing: 12) {
                        Avatar(name: online?.name ?? entry.name, path: online?.avatarPath).accessibilityHidden(true)
                        VStack(alignment: .leading, spacing: 4) {
                            Text(online?.name ?? entry.name)
                            Text(entry.serverName).font(.subheadline).foregroundStyle(palette.muted)
                        }
                        Spacer(minLength: 0)
                        Button { client.unblock(server: entry.server, uid: entry.uid) } label: {
                            Text(L10n.string("member_unblock")).frame(minHeight: 44).contentShape(Rectangle())
                        }.foregroundStyle(palette.disconnect)
                    }.padding(.horizontal, 16).padding(.vertical, 8).background(palette.card, in: RoundedRectangle(cornerRadius: palette.cardRadius))
                }
            }.settingsContent()
        }.background(palette.background.ignoresSafeArea())
            .navigationBarHidden(settingsContext?.tablet == true).navigationTitle(L10n.string("members_blocked")).navigationBarTitleDisplayMode(.inline)
    }
}

struct PokeNotice: Identifiable {
    let id = UUID()
    let connection: ServerConnectionTarget
    let uid, name, text: String
    var count = 1
}

private final class PokeNotifications: NSObject, UNUserNotificationCenterDelegate {
    static let shared = PokeNotifications()

    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse,
                                withCompletionHandler completionHandler: @escaping () -> Void) {
        let data = response.notification.request.content.userInfo
        guard let server = data["server"] as? String, let connection = data["connectionId"] as? String else { completionHandler(); return }
        if let conversation = data["conversation"] as? String, let id = data["id"] as? String {
            Task { @MainActor in
                Client.shared.mentionRoute = MentionRoute(connection: .init(serverId: server, connectionId: connection),
                                                         conversation: conversation, id: id)
                completionHandler()
            }
            return
        }
        guard let uid = data["uid"] as? String else { completionHandler(); return }
        Task { @MainActor in
            Client.shared.pokeRoute = PokeNotice(connection: .init(serverId: server, connectionId: connection),
                                                uid: uid, name: "", text: "")
            completionHandler()
        }
    }
}

extension Client {
    func receiveMention(_ event: [String: Any]) {
        guard UIApplication.shared.applicationState == .background,
              let server = event["server"] as? String, let connection = event["connectionId"] as? String,
              let conversation = event["conversation"] as? String, let id = event["id"] as? String,
              let name = event["name"] as? String, let channel = event["channel"] as? String else { return }
        let content = UNMutableNotificationContent()
        content.title = L10n.format(event["mention"] as? String == "everyone" ? "mention_everyone" : "mention_personal", name)
        content.body = channel
        content.userInfo = ["server": server, "connectionId": connection, "conversation": conversation, "id": id]
        UNUserNotificationCenter.current().add(.init(identifier: "mention-\(connection)-\(conversation)", content: content, trigger: nil))
    }

    func receivePoke(_ event: [String: Any]) {
        guard let uid = event["uid"] as? String, let name = event["name"] as? String,
              let server = event["server"] as? String, let connection = event["connectionId"] as? String else { return }
        let text = event["text"] as? String ?? ""
        let target = ServerConnectionTarget(serverId: server, connectionId: connection)
        if UIApplication.shared.applicationState == .background {
            let content = UNMutableNotificationContent()
            content.title = L10n.format("poke_received", name)
            content.body = String(text.prefix(180))
            content.userInfo = ["server": server, "connectionId": connection, "uid": uid]
            UNUserNotificationCenter.current().add(.init(identifier: "poke-\(connection)-\(uid)", content: content, trigger: nil))
            return
        }
        if event["feedback"] as? Bool == true { UIImpactFeedbackGenerator(style: .light).impactOccurred() }
        guard openPrivateUID != uid, event["notify"] as? Bool == true else { return }
        var notice = PokeNotice(connection: target, uid: uid, name: name, text: text)
        if let i = pokeQueue.firstIndex(where: { $0.uid == uid && $0.connection == target }) {
            notice.count = pokeQueue[i].count + 1
            pokeQueue[i] = notice
        } else if pokeQueue.count < 12 { pokeQueue.append(notice) }
    }

    func finishPoke(status: String) {
        let completion = pokeCompletion
        pokeCompletion = nil
        completion?.finish(status)
    }

    func promptPoke(_ target: MemberTarget, note: String = "", errorKey: String? = nil,
                    sent: @escaping () -> Void) {
        guard pokeCompletion == nil else { return }
        guard let uid = target.member.uid, target.matches(state), !isBlocked(uid) else {
            showError(.key("error_user_connection_changed"))
            return
        }
        let root = UIApplication.shared.connectedScenes.compactMap { ($0 as? UIWindowScene)?.keyWindow }.first
        var presenter = root?.rootViewController
        while let next = presenter?.presentedViewController { presenter = next }
        let alert = UIAlertController(title: L10n.string("poke"),
            message: [target.member.name, errorKey.map { L10n.string($0) }].compactMap { $0 }.joined(separator: "\n"),
            preferredStyle: .alert)
        alert.addTextField { field in
            field.placeholder = L10n.string("poke_note")
            field.text = note
        }
        alert.addAction(UIAlertAction(title: L10n.string("action_cancel"), style: .cancel))
        alert.addAction(UIAlertAction(title: L10n.string("poke"), style: .default) { [weak alert, weak self] _ in
            guard let self, let alert, self.pokeCompletion == nil else { return }
            let text = alert.textFields?.first?.text ?? ""
            let request = UUID().uuidString
            self.pokeCompletion = (request, { [weak self] status in
                if status == "sent" { sent(); return }
                let key: String
                switch status {
                case "permission": key = "poke_denied"
                case "cooldown": key = "poke_cooldown"
                case "length": key = "chat_message_too_long"
                case "unconfirmed": key = "error_message_unconfirmed_after_reconnect"
                case "changed": key = "error_user_connection_changed"
                default: key = "error_message_send_failed"
                }
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) {
                    guard let self else { return }
                    guard target.matches(self.state) else { self.showError(.key(key)); return }
                    self.promptPoke(target, note: text, errorKey: key, sent: sent)
                }
            })
            DispatchQueue.main.asyncAfter(deadline: .now() + 32) { [weak self] in
                if self?.pokeCompletion?.id == request { self?.finishPoke(status: "unconfirmed") }
            }
            guard target.matches(self.state), !self.isBlocked(uid) else { self.finishPoke(status: "changed"); return }
            guard text.utf8.count <= 8192 else { self.finishPoke(status: "length"); return }
            do {
                try self.send(["type": "send_poke", "target": target.payload, "uid": uid,
                               "request": request, "message": text])
            } catch { self.finishPoke(status: "send") }
        })
        presenter?.present(alert, animated: true)
    }
}

struct PokeBanner: View {
    @ObservedObject var client: Client
    @Environment(\.appPalette) private var palette

    var body: some View {
        VStack {
            if let notice = client.pokeQueue.first {
                let peer = client.state.onlineMember(uid: notice.uid)
                HStack(spacing: 8) {
                    Button {
                        dismiss(notice)
                        client.pokeRoute = notice
                    } label: {
                        HStack(spacing: 10) {
                            Avatar(name: notice.name, path: peer?.avatarPath, speaking: false, size: 34,
                                   member: peer).accessibilityHidden(true)
                            VStack(alignment: .leading, spacing: 3) {
                                Text(L10n.format("poke_received", notice.name) + (notice.count > 1 ? " ×\(notice.count)" : ""))
                                    .font(.subheadline.bold()).lineLimit(2)
                                if !notice.text.isEmpty {
                                    Text(verbatim: notice.text).font(.footnote).foregroundStyle(palette.muted).lineLimit(2)
                                }
                            }
                            Spacer(minLength: 0)
                        }.frame(minHeight: 44).contentShape(Rectangle())
                    }
                    Button { dismiss(notice) } label: {
                        AppIcon(name: "plus", size: 20).rotationEffect(.degrees(45)).frame(width: 44, height: 44)
                    }.accessibilityLabel(L10n.string("action_close") + " " + L10n.string("poke"))
                }
                .foregroundStyle(palette.text).padding(.leading, 14).padding(6)
                .background(palette.card.opacity(palette.glass ? 0.95 : 1), in: RoundedRectangle(cornerRadius: 22))
                .appGlass(palette, radius: 22).shadow(color: .black.opacity(0.14), radius: 8, y: 3)
                .padding(.horizontal, 12).padding(.top, 6).frame(maxWidth: 580)
                .gesture(DragGesture().onEnded { if $0.translation.height < -18 { dismiss(notice) } })
                .transition(.move(edge: .top).combined(with: .opacity))
                .accessibilityElement(children: .contain)
                .task(id: notice.id) {
                    do { try await Task.sleep(nanoseconds: 4_000_000_000) } catch { return }
                    dismiss(notice)
                }
            }
        }.animation(.easeInOut(duration: 0.25), value: client.pokeQueue.first?.id)
    }
    private func dismiss(_ notice: PokeNotice) {
        client.pokeQueue.removeAll { $0.id == notice.id }
    }
}
