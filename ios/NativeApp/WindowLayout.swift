import SwiftUI
import UIKit

// Capacity describes the window, independently of the user's navigation or panel choices.
struct WindowLayout: Equatable {
    enum Columns { case single, double, triple }
    let size: CGSize
    let insets: UIEdgeInsets
    let content: CGRect
    let fontScale: CGFloat
    let capacity: Columns
    let compactLandscape: Bool
    // Capacity alone never opens a page.
    func displayed(channelHome: Bool = false, members: Bool = false) -> Columns {
        guard channelHome, supportsTwo, fontScale < 1.5 else { return .single }
        return members && supportsThree ? .triple : .double
    }
    private var standardSidebarWidth: CGFloat {
        let minimum = 300 + 160 * max(0, fontScale - 1)
        return min(390, max(minimum, (300 + (content.width - 744) * 0.14).rounded()))
    }
    var sidebarWidth: CGFloat {
        guard supportsTwo, size.height > size.width else { return standardSidebarWidth }
        let minimum = 300 + 160 * max(0, fontScale - 1)
        return max(minimum, (content.width - 1) * 0.45)
    }
    // Keep 360 + 160e for the conversation even at the lower edge of
    // the hysteresis band. Both sidebars have an upper bound on wide screens.
    var membersWidth: CGFloat {
        let minimum = 280 + 140 * max(0, fontScale - 1)
        return min(350, max(minimum, (280 + (content.width - 986) * 0.10).rounded()))
    }
    var tripleSidebarWidth: CGFloat {
        let main = 360 + 160 * max(0, fontScale - 1)
        return min(standardSidebarWidth, max(0, content.width - main - membersWidth - 2))
    }
    var compact: Bool { capacity == .single }
    var supportsTwo: Bool { capacity != .single }
    var supportsThree: Bool { capacity == .triple }

    init(size: CGSize, insets: UIEdgeInsets, fontScale: CGFloat, previous: Columns = .single, phone: Bool = false) {
        compactLandscape = phone && size.width > size.height
        self.size = size
        self.insets = insets
        self.fontScale = fontScale
        content = CGRect(x: insets.left, y: insets.top,
                         width: max(0, size.width - insets.left - insets.right),
                         height: max(0, size.height - insets.top - insets.bottom))
        // Reserve more room for text without scaling down controls at small type sizes.
        let extra = max(0, fontScale - 1)
        // In a short phone window budget for a 300 pt list, 320 pt chat,
        // one divider and a single row of controls in each pane.
        let pair = (compactLandscape ? 621 : 681) + 320 * extra
        let triple = pair + 1 + 280 + 140 * extra
        let height = (compactLandscape ? 280 : 388) + 128 * extra
        if !compactLandscape, content.width >= triple + (previous == .triple ? 0 : 24),
           content.height >= height + (previous == .triple ? 0 : 16) {
            capacity = .triple
        } else if content.width >= pair + (previous == .single ? 24 : 0),
                  content.height >= height + (previous == .single ? 16 : 0) {
            capacity = .double
        } else {
            capacity = .single
        }
    }
}

// Inject the reference once. Only a layout consumer needs to observe changes.
final class WindowLayoutStore: ObservableObject {
    @Published private(set) var current: WindowLayout?
    @Published fileprivate(set) var windowed = false

    func measure(size: CGSize, insets: UIEdgeInsets, fontScale: CGFloat) {
        guard size.width > 0, size.height > 0 else { return }
        let next = WindowLayout(size: size, insets: insets, fontScale: fontScale,
                                previous: current?.capacity ?? .single,
                                phone: UIDevice.current.userInterfaceIdiom == .phone)
        if next != current { current = next }
    }
}

struct WindowLayoutProbe: UIViewRepresentable {
    let store: WindowLayoutStore
    @ScaledMetric(relativeTo: .body) private var bodySize: CGFloat = 17

    func makeUIView(context: Context) -> Probe { Probe() }
    func updateUIView(_ view: Probe, context: Context) {
        view.store = store
        view.fontScale = bodySize / 17
        view.setNeedsLayout()
    }

    final class Probe: UIView {
        weak var store: WindowLayoutStore?
        var fontScale: CGFloat = 1
        private var pending = false

        override func safeAreaInsetsDidChange() {
            super.safeAreaInsetsDidChange()
            setNeedsLayout()
        }

        override func layoutSubviews() {
            super.layoutSubviews()
            guard !pending else { return }
            pending = true
            DispatchQueue.main.async { [weak self] in
                guard let self else { return }
                self.pending = false
                // UIWindow bounds exclude neither the system safe area nor the keyboard.
                // Read the container insets once, before any page consumes them.
                guard let window = self.window else { return }
                // Window controls can overlap custom leading buttons in a floating scene.
                // This flag only affects chrome. Capacity always uses the window itself.
                if #available(iOS 26, *), let scene = window.windowScene {
                    let windowed = scene.effectiveGeometry.coordinateSpace.bounds.size != scene.screen.bounds.size
                    if self.store?.windowed != windowed { self.store?.windowed = windowed }
                }
                self.store?.measure(size: window.bounds.size, insets: window.safeAreaInsets, fontScale: self.fontScale)
            }
        }
    }
}

// Keep scroll offsets outside a transient compact / split host. A mounted
// scroll view remains responsible for its own layout and gesture state.
final class PaneScrollPositions {
    var offsets: [String: CGFloat] = [:]
}

struct PaneScrollAnchor: UIViewRepresentable {
    let positions: PaneScrollPositions
    let key: String

    func makeUIView(context: Context) -> Anchor { Anchor() }
    func updateUIView(_ view: Anchor, context: Context) {
        view.bind(positions, key)
    }
    static func dismantleUIView(_ view: Anchor, coordinator: ()) { view.unbind() }

    final class Anchor: UIView {
        private var positions: PaneScrollPositions?
        private var key: String?
        private weak var scroll: UIScrollView?
        private var pending: CGFloat?
        private var observation: NSKeyValueObservation?

        func bind(_ next: PaneScrollPositions, _ name: String) {
            guard positions !== next || key != name else { return }
            unbind()
            positions = next
            key = name
            pending = next.offsets[name]
            setNeedsLayout()
        }

        func unbind() {
            observation = nil
            scroll = nil
            positions = nil
            key = nil
        }

        override func layoutSubviews() {
            super.layoutSubviews()
            var ancestor = superview
            while ancestor != nil && !(ancestor is UIScrollView) { ancestor = ancestor?.superview }
            guard let view = ancestor as? UIScrollView, let key, let positions else { return }
            if scroll !== view {
                scroll = view
                observation = view.observe(\.contentOffset) { [weak self] view, _ in
                    guard self?.scroll === view, view.isTracking || view.isDragging || view.isDecelerating else { return }
                    self?.pending = nil
                    positions.offsets[key] = max(0, view.contentOffset.y + view.adjustedContentInset.top)
                }
            }
            guard pending != nil else { return }
            DispatchQueue.main.async { [weak self, weak view] in
                guard let self, let view, self.scroll === view, let y = self.pending,
                      !view.isDragging, view.bounds.height > 0, view.contentSize.height > 0 else { return }
                let bottom = view.contentSize.height + view.adjustedContentInset.bottom - view.bounds.height
                view.setContentOffset(CGPoint(x: view.contentOffset.x,
                    y: max(-view.adjustedContentInset.top, min(y - view.adjustedContentInset.top, bottom))), animated: false)
                if bottom > 0 { self.pending = nil }
            }
        }
    }
}
