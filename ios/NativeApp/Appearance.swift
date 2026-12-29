import SwiftUI
import UIKit

enum AppTheme: String, CaseIterable {
    case classic, glass

    var title: String { L10n.string(self == .classic ? "appearance_default" : "appearance_glass") }
    static var supported: [Self] {
        if #available(iOS 26, *) { return allCases }
        return [.classic]
    }
}

enum DisplayMode: String, CaseIterable {
    case system, light, dark
    var scheme: ColorScheme? {
        switch self {
        case .system: nil
        case .light: .light
        case .dark: .dark
        }
    }
}

enum Accent: String, CaseIterable {
    case indigo, blue, purple, pink, red, orange, green, cyan

    // Solid fill (white content), light foreground, dark foreground.
    var tones: (fill: UInt32, light: UInt32, dark: UInt32) {
        switch self {
        case .indigo: (0x5865F2, 0x414DC7, 0xB8BEFF)
        case .blue:   (0x1565C0, 0x1255A6, 0x83BEFF)
        case .purple: (0x8546C6, 0x7332AD, 0xD5A6FF)
        case .pink:   (0xB82B74, 0xA32163, 0xFF9FD0)
        case .red:    (0xB53536, 0xA22929, 0xFFAAA2)
        case .orange: (0xAC490D, 0x913D08, 0xFFB37C)
        case .green:  (0x12734D, 0x0E6242, 0x7DDFB0)
        case .cyan:   (0x006E80, 0x005F72, 0x72D9EC)
        }
    }
}

@MainActor final class AppearanceSettings: ObservableObject {
    private let defaults: UserDefaults
    private static let key = "mobilespeak.appearance.theme"
    private static let modeKey = "mobilespeak.appearance.mode"
    @Published private(set) var theme: AppTheme
    @Published private(set) var mode: DisplayMode
    @Published private var accents: [AppTheme: Accent]

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        let stored = AppTheme(rawValue: defaults.string(forKey: Self.key) ?? "")
        let active = stored.flatMap { AppTheme.supported.contains($0) ? $0 : nil } ?? .classic
        theme = active
        // Migrate the currently visible choice once, including an implicit per-theme default.
        if let shared = defaults.string(forKey: Self.modeKey).flatMap(DisplayMode.init(rawValue:)) {
            mode = shared
        } else {
            let old = defaults.string(forKey: "mobilespeak.appearance.\(active.rawValue).mode")
            let initial = old.flatMap(DisplayMode.init(rawValue:)) ?? (active == .classic ? .dark : .system)
            mode = initial
            defaults.set(initial.rawValue, forKey: Self.modeKey)
        }
        accents = Dictionary(uniqueKeysWithValues: AppTheme.allCases.map { theme in
            let value = defaults.string(forKey: "mobilespeak.appearance.\(theme.rawValue).accent")
            return (theme, value.flatMap(Accent.init(rawValue:)) ?? .indigo)
        })
    }

    func accent(for theme: AppTheme) -> Accent { accents[theme] ?? .indigo }

    func select(_ next: AppTheme) {
        guard next != theme, AppTheme.supported.contains(next) else { return }
        defaults.set(next.rawValue, forKey: Self.key)
        theme = next
    }

    func update(mode: DisplayMode) {
        guard self.mode != mode else { return }
        defaults.set(mode.rawValue, forKey: Self.modeKey)
        self.mode = mode
    }

    func update(accent: Accent) {
        guard self.accent(for: theme) != accent else { return }
        defaults.set(accent.rawValue, forKey: "mobilespeak.appearance.\(theme.rawValue).accent")
        accents[theme] = accent
    }
}

struct AppPalette: Equatable {
    var theme: AppTheme = .classic
    var dark = true
    var preset: Accent = .indigo
    var increasedContrast = false

    var glass: Bool { theme == .glass }
    var original: Bool { !glass && dark && preset == .indigo && !increasedContrast }
    var cardRadius: CGFloat { glass ? 22 : 14 }
    var inputRadius: CGFloat { glass ? 18 : 5 }
    var background: Color { glass ? Color(uiColor: .systemGroupedBackground) : tone(0x2B2D31, 0xF3F5F9) }
    var bottom: Color { glass ? background : tone(0x292B2F, 0xEAEDF3) }
    var card: Color { glass ? Color(uiColor: .secondarySystemGroupedBackground) : tone(0x36393F, 0xFFFFFF) }
    var text: Color { glass || increasedContrast ? Color.primary : tone(0xF2F3F5, 0x202431) }
    var muted: Color { increasedContrast ? text : glass ? tone(0xBABAC2, 0x555562) : tone(original ? 0x949BA4 : 0xAEB5BF, 0x555F70) }
    var border: Color { increasedContrast ? muted : glass ? Color(uiColor: .separator) : tone(0x3A3E46, 0xD3D9E3) }
    var accent: Color { original ? fill : tone(preset.tones.dark, preset.tones.light) }
    var fill: Color { Color(hex: preset.tones.fill) }
    var onFill: Color { original ? text : .white }
    func messageTime(own: Bool) -> Color {
        if own { return .white }
        return original ? Color(hex: 0xAEB5BF) : muted
    }
    var selected: Color { original ? Color(hex: 0x3A3D42) : accent.opacity(dark ? 0.17 : 0.11) }
    var onSelected: Color { original ? text : accent }
    var link: Color { accent }
    var selectionMark: Color { tone(preset.tones.dark, preset.tones.light) }
    var green: Color { tone(original ? 0x23A559 : 0x64DD98, 0x087342) }
    var transmitting: Color { original ? green : Color(hex: 0x087342) }
    var disconnect: Color { tone(original ? 0xC83F4A : 0xFF9DA5, 0xB31B38) }
    var badge: Color { tone(0xC83F4A, 0xB31B38) }
    var errorBackground: Color { tone(0x542A30, 0xFFE1E5) }
    var warning: Color { tone(0xFFB340, 0x8B4B00) }
    var blocked: Color { tone(0x202225, 0xFFE1E5) }
    var icon: Color { original ? .white : text }
    var input: Color { glass ? Color(uiColor: .tertiarySystemFill) : tone(0x000000, 0xFFFFFF) }
    var placeholder: Color { original ? Color(hex: 0x646468) : muted }
    var menuDestructive: UIColor {
        if #available(iOS 26, *), original { return UIColor(red: 1, green: 85 / 255, blue: 90 / 255, alpha: 1) }
        return .systemRed
    }
    func tone(_ night: UInt32, _ day: UInt32) -> Color { Color(hex: dark ? night : day) }

    func network(_ grade: NetworkGrade?, loss: Bool = false) -> Color {
        switch grade {
        case .good: tone(0x3DBE78, 0x087342)
        case .fair: loss ? tone(0xFF8000, 0xA34300) : tone(0xE9B44C, 0x805B00)
        case .poor: loss ? tone(original ? 0x581C87 : 0xD5A6FF, 0x6E329D) : tone(0xFF375F, 0xB31B38)
        case nil: muted
        }
    }
}

// Baseline for standalone hosts and existing rendering tests.
let Palette = AppPalette()
private struct PaletteKey: EnvironmentKey { static let defaultValue = Palette }
extension EnvironmentValues {
    var appPalette: AppPalette {
        get { self[PaletteKey.self] }
        set { self[PaletteKey.self] = newValue }
    }
}

struct AppAppearance: ViewModifier {
    @ObservedObject var settings: AppearanceSettings
    @Environment(\.colorScheme) private var scheme
    @Environment(\.colorSchemeContrast) private var contrast

    func body(content: Content) -> some View {
        let palette = AppPalette(theme: settings.theme, dark: (settings.mode.scheme ?? scheme) == .dark,
                                 preset: settings.accent(for: settings.theme), increasedContrast: contrast == .increased)
        content.environment(\.appPalette, palette)
            .environmentObject(settings)
            .tint(palette.accent)
            .preferredColorScheme(settings.mode.scheme)
    }
}

extension View {
    func drawerToolCard(_ palette: AppPalette) -> some View {
        let shape = RoundedRectangle(cornerRadius: palette.cardRadius)
        return padding(16).frame(minHeight: 72)
            .background(palette.card).clipShape(shape)
            .overlay {
                if palette.glass && !palette.dark {
                    shape.strokeBorder(palette.border, lineWidth: palette.increasedContrast ? 1.5 : 0.75)
                        .allowsHitTesting(false)
                }
            }
    }

    // Keep the content and its recognizers in place when the material changes.
    func appGlass(_ palette: AppPalette, radius: CGFloat = 36, interactive: Bool = false) -> some View {
        background {
            if #available(iOS 26, *), palette.glass {
                Color.clear.glassEffect(.regular.interactive(interactive), in: .rect(cornerRadius: radius))
                    .allowsHitTesting(false)
            }
        }
    }

    @ViewBuilder func appProminent(_ palette: AppPalette, tint: Color? = nil) -> some View {
        if #available(iOS 26, *), palette.glass {
            buttonStyle(.glassProminent).tint(tint ?? palette.fill)
        } else {
            buttonStyle(.borderedProminent).tint(tint ?? palette.fill)
        }
    }
}

// Only the tab strip changes. HomeView still owns all three scroll positions and navigation links.
@available(iOS 26, *)
struct GlassTabs: UIViewRepresentable {
    @Binding var selection: Int
    // L10n reads UserDefaults, so expose locale changes to SwiftUI even when selection and badges stay unchanged.
    let locale: Locale
    let channels: Int
    let members: Int
    var sidebar = false
    @Environment(\.appPalette) private var palette

    final class Coordinator: NSObject, UITabBarDelegate {
        var selection: Binding<Int>
        init(_ selection: Binding<Int>) { self.selection = selection }
        func tabBar(_ tabBar: UITabBar, didSelect item: UITabBarItem) {
            selection.wrappedValue = item.tag
        }
    }
    func makeCoordinator() -> Coordinator { Coordinator($selection) }
    // Keep the tab bar inside a stable UIKit hierarchy. SwiftUI can then
    // change the host's modal interaction state without resizing the bar.
    private final class PadTabHost: UIView {
        let bar = UITabBar()
        override init(frame: CGRect) {
            super.init(frame: frame)
            addSubview(bar)
            bar.translatesAutoresizingMaskIntoConstraints = false
            NSLayoutConstraint.activate([
                bar.leadingAnchor.constraint(equalTo: leadingAnchor),
                bar.trailingAnchor.constraint(equalTo: trailingAnchor),
                bar.topAnchor.constraint(equalTo: topAnchor),
                bar.heightAnchor.constraint(equalToConstant: GlassTabs.height)
            ])
        }

        required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    }

    static let height: CGFloat = 64

    func makeUIView(context: Context) -> UIView {
        let host = UIDevice.current.userInterfaceIdiom == .pad ? PadTabHost(frame: .zero) : nil
        let bar: UITabBar = host?.bar ?? UITabBar()
        bar.delegate = context.coordinator
        let titleFont = UIFont.systemFont(ofSize: 12, weight: .bold)
        bar.items = ["number", "person.2.fill", "gearshape.fill"].enumerated().map {
            let item = UITabBarItem(title: nil, image: UIImage(systemName: $0.element), tag: $0.offset)
            item.setTitleTextAttributes([.font: titleFont], for: .normal)
            item.setTitleTextAttributes([.font: titleFont], for: .selected)
            return item
        }
        if let host { return host }
        return bar
    }
    func updateUIView(_ view: UIView, context: Context) {
        guard let bar = (view as? PadTabHost)?.bar ?? (view as? UITabBar) else { return }
        context.coordinator.selection = $selection
        // The enclosing iPad window can be regular while this bar has only
        // 300 pt. Use UIKit's stacked layout without changing the other pane.
        if sidebar {
            if !bar.traitOverrides.contains(UITraitHorizontalSizeClass.self) {
                bar.traitOverrides.horizontalSizeClass = .compact
            }
        } else if bar.traitOverrides.contains(UITraitHorizontalSizeClass.self) {
            bar.traitOverrides.remove(UITraitHorizontalSizeClass.self)
        }
        let tint = UIColor(palette.accent)
        if bar.tintColor != tint { bar.tintColor = tint }
        for item in bar.items ?? [] {
            let title = L10n.string(["tab_channels", "tab_members", "tab_settings"][item.tag])
            let count = [channels, members, 0][item.tag]
            let badge = count > 0 ? (count > 99 ? "99+" : String(count)) : nil
            if item.title != title { item.title = title }
            if item.badgeValue != badge { item.badgeValue = badge }
            if item.tag == selection && bar.selectedItem !== item { bar.selectedItem = item }
        }
    }
}

struct AppearancePage: View {
    @Environment(\.settingsContext) private var settingsContext
    @EnvironmentObject private var settings: AppearanceSettings
    @Environment(\.appPalette) private var palette
    @Environment(\.sizeCategory) private var category

    @ScaledMetric(relativeTo: .subheadline) private var previewWidth: CGFloat = 132

    private var previewColumns: [GridItem] {
        // At most two columns, including landscape and the single-theme iOS 15–18 case.
        if AppTheme.supported.count == 1 || category.isAccessibilityCategory {
            return [GridItem(.flexible())]
        }
        return [GridItem(.adaptive(minimum: max(132, previewWidth)), spacing: 12)]
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                section("appearance_theme") {
                    LazyVGrid(columns: previewColumns, spacing: 12) {
                        ForEach(AppTheme.supported, id: \.self) { theme in
                            themeButton(theme)
                        }
                    }
                }
                section("appearance_mode") {
                    VStack(spacing: 0) {
                        ForEach(DisplayMode.allCases, id: \.self) { mode in
                            if mode != .system { Divider().padding(.leading, 16) }
                            let chosen = settings.mode == mode
                            Button { settings.update(mode: mode) } label: {
                                HStack {
                                    Text(L10n.string("appearance_" + mode.rawValue))
                                    Spacer()
                                    if chosen { Image(systemName: "checkmark").foregroundStyle(palette.selectionMark).accessibilityHidden(true) }
                                }.frame(minHeight: 52).padding(.horizontal, 16).contentShape(Rectangle())
                            }
                            .buttonStyle(.plain)
                            .accessibilityAddTraits(chosen ? .isSelected : [])
                            .accessibilityIdentifier("mode-" + mode.rawValue)
                        }
                    }.background(palette.card, in: RoundedRectangle(cornerRadius: palette.cardRadius))
                }
                section("appearance_accent") {
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 4), count: 4), spacing: 6) {
                        ForEach(Accent.allCases, id: \.self) { accent in
                            let chosen = accent == settings.accent(for: settings.theme)
                            let color = Color(hex: accent.tones.fill)
                            Button { settings.update(accent: accent) } label: {
                                Circle().fill(color).frame(width: 34, height: 34)
                                    .overlay {
                                        if chosen {
                                            Image(systemName: "checkmark").font(.system(size: 16, weight: .bold)).foregroundStyle(.white)
                                            Circle().stroke(palette.text, lineWidth: 2).padding(-4)
                                        }
                                    }.frame(maxWidth: .infinity, minHeight: 48).contentShape(Rectangle())
                            }.buttonStyle(.plain)
                                .accessibilityLabel(L10n.string("accent_" + accent.rawValue))
                                .accessibilityAddTraits(chosen ? .isSelected : [])
                                .accessibilityIdentifier("accent-" + accent.rawValue)
                        }
                    }.padding(10).background(palette.card, in: RoundedRectangle(cornerRadius: palette.cardRadius))
                }
            }.settingsContent(maxWidth: 405)
        }.foregroundStyle(palette.text).background(palette.background.ignoresSafeArea())
            .navigationBarHidden(settingsContext?.tablet == true).navigationBarTitleDisplayMode(.inline)
            .navigationTitle(L10n.string("settings_appearance"))
    }

    private func section<Content: View>(_ key: String, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(L10n.string(key)).font(.headline).accessibilityAddTraits(.isHeader)
            content()
        }
    }

    private func themeButton(_ theme: AppTheme) -> some View {
        let selected = theme == settings.theme
        let preview = AppPalette(theme: theme, dark: palette.dark, preset: settings.accent(for: theme), increasedContrast: palette.increasedContrast)
        let shape = RoundedRectangle(cornerRadius: palette.cardRadius)
        return Button { settings.select(theme) } label: {
            VStack(spacing: 10) {
                ThemePreview(p: preview)
                    .environment(\.appPalette, preview)
                    .environment(\.colorScheme, preview.dark ? .dark : .light)
                HStack(spacing: 5) {
                    Text(theme.title).font(.subheadline.weight(.semibold)).fixedSize(horizontal: false, vertical: true)
                    Spacer(minLength: 0)
                    Image(systemName: selected ? "checkmark.circle.fill" : "circle")
                        .foregroundStyle(selected ? palette.selectionMark : palette.muted)
                }.padding(.horizontal, 4)
            }.padding(10).background(palette.card, in: shape)
                .overlay(shape.strokeBorder(selected ? palette.selectionMark : palette.border, lineWidth: selected ? 2 : 1))
                .contentShape(shape)
        }.buttonStyle(.plain)
            .accessibilityLabel(theme.title)
            .accessibilityAddTraits(selected ? .isSelected : [])
            .accessibilityIdentifier("theme-" + theme.rawValue)
    }
}

private extension View {
    @ViewBuilder func previewBar(_ p: AppPalette, radius: CGFloat) -> some View {
        if #available(iOS 26, *), p.glass {
            glassEffect(.regular, in: .rect(cornerRadius: radius))
        } else {
            self
        }
    }
}

private struct ThemePreview: View {
    let p: AppPalette

    var body: some View {
        if #available(iOS 26, *), p.glass {
            GlassEffectContainer(spacing: 3) { miniature }
        } else {
            miniature
        }
    }

    private var miniature: some View {
        VStack(spacing: 6) {
            HStack(spacing: 5) {
                Circle().fill(p.fill).frame(width: 11, height: 11)
                Capsule().fill(p.text).frame(width: 43, height: 4)
                Spacer()
            }.padding(5).previewBar(p, radius: 11)
            ForEach(0..<2) { index in
                HStack(spacing: 5) {
                    AppIcon(name: "channels", size: 11)
                    Capsule().frame(width: index == 0 ? 37 : 26, height: 3)
                    Spacer()
                    Circle().fill(p.green).frame(width: 6, height: 6)
                }.foregroundStyle(index == 0 ? p.onSelected : p.muted).padding(6).frame(minHeight: 27)
                    .background(index == 0 ? p.selected : p.card, in: RoundedRectangle(cornerRadius: p.cardRadius / 3))
                    .overlay(RoundedRectangle(cornerRadius: p.cardRadius / 3).stroke(index == 0 ? p.accent : p.border))
            }
            HStack {
                AppIcon(name: "waveform", size: 11).foregroundStyle(p.green)
                Spacer()
                AppIcon(name: "mic-on", size: 11)
                AppIcon(name: "speaker-on", size: 11)
            }.padding(6).background(p.glass ? Color.clear : p.bottom).previewBar(p, radius: 12)
            HStack {
                AppIcon(name: "channels", size: 11).foregroundStyle(p.accent)
                Spacer()
                AppIcon(name: "members", size: 11)
                Spacer()
                AppIcon(name: "settings", size: 11)
            }.foregroundStyle(p.muted).padding(.horizontal, 14).padding(.vertical, 6).background(p.glass ? Color.clear : p.bottom).previewBar(p, radius: 12)
        }.foregroundStyle(p.text)
            .padding(8).background(p.background, in: RoundedRectangle(cornerRadius: 10)).accessibilityHidden(true)
    }
}
