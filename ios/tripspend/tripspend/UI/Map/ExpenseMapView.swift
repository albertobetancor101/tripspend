import MapKit
import SwiftUI

/// Pestaña Mapa: marcadores del color e icono de su categoría, tarjeta inferior
/// al seleccionar uno y acceso al mismo detalle que desde la lista.
struct ExpenseMapView: View {

    let container: AppContainer
    @State private var viewModel: ExpenseMapViewModel
    @State private var position: MapCameraPosition = .automatic
    @State private var path = NavigationPath()

    init(container: AppContainer) {
        self.container = container
        _viewModel = State(initialValue: container.makeMapViewModel())
    }

    var body: some View {
        NavigationStack(path: $path) {
            content
                .navigationTitle(Text("Map"))
                .navigationBarTitleDisplayMode(.inline)
                .navigationDestination(for: UUID.self) { id in
                    ExpenseDetailView(container: container, id: id)
                }
        }
        .task(id: viewModel.changes.revision) { viewModel.load() }
    }

    @ViewBuilder
    private var content: some View {
        if viewModel.loadFailed {
            ContentUnavailableView {
                Label("The expenses could not be read.", systemImage: "exclamationmark.triangle")
            } actions: {
                Button("Retry") { viewModel.load() }
            }
        } else if viewModel.visibleExpenses.isEmpty {
            ContentUnavailableView {
                Label("No expenses to show", systemImage: "map")
            } description: {
                Text("Expenses with a location will appear here as markers.")
            } actions: {
                if viewModel.filter.isActive {
                    Button("Remove filter") { viewModel.clearFilter() }
                }
            }
        } else {
            map
        }
    }

    private var map: some View {
        Map(position: $position, selection: $viewModel.selectedID) {
            ForEach(viewModel.markers) { expense in
                Annotation(expense.concept, coordinate: expense.mapCoordinate, anchor: .bottom) {
                    MarkerPin(category: expense.category, selected: expense.id == viewModel.selectedID)
                        .accessibilityLabel(Text("\(expense.category.title): \(expense.concept)"))
                        .accessibilityHint(Text("Double tap to select it."))
                }
                .tag(expense.id)
            }
        }
        .mapControls {
            MapCompass()
            MapScaleView()
        }
        .safeAreaInset(edge: .top) { infoBanner }
        .safeAreaInset(edge: .bottom) {
            if let expense = viewModel.selectedExpense {
                MapCard(expense: expense) {
                    path.append(expense.id)
                } onClose: {
                    viewModel.selectedID = nil
                }
                .padding()
                .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
        .animation(.snappy, value: viewModel.selectedID)
        .onChange(of: viewModel.markers.map(\.id)) { _, _ in
            // Reencuadra el mapa cuando cambian los gastos visibles (p. ej. al filtrar).
            position = .automatic
        }
    }

    /// Avisos: filtro activo y gastos sin ubicación que no se dibujan.
    @ViewBuilder
    private var infoBanner: some View {
        let hidden = viewModel.withoutLocationCount
        if hidden > 0 || viewModel.filter.isActive {
            VStack(alignment: .leading, spacing: 6) {
                Text("\(viewModel.markers.count) expenses on the map")
                    .font(.subheadline.weight(.semibold))
                if hidden > 0 {
                    Label {
                        Text("\(hidden) expenses have no location and are not shown.")
                    } icon: {
                        Image(systemName: "mappin.slash")
                    }
                    .font(.footnote)
                }
                if viewModel.filter.isActive {
                    HStack {
                        Label("Filter active", systemImage: "line.3.horizontal.decrease.circle.fill")
                            .font(.footnote)
                        Spacer()
                        Button("Remove filter") { viewModel.clearFilter() }
                            .font(.footnote)
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(12)
            .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 12))
            .padding(.horizontal)
            .padding(.top, 8)
            .accessibilityElement(children: .combine)
        }
    }
}

/// Marcador con el color y el icono de la categoría (no depende solo del color).
private struct MarkerPin: View {
    let category: Category
    let selected: Bool

    var body: some View {
        let size: CGFloat = selected ? 44 : 34
        VStack(spacing: 0) {
            Image(systemName: category.systemImage)
                .font(.system(size: size * 0.42, weight: .semibold))
                .foregroundStyle(.white)
                .frame(width: size, height: size)
                .background(category.color, in: Circle())
                .overlay(Circle().stroke(.white, lineWidth: selected ? 3 : 2))
                .shadow(radius: selected ? 4 : 2)
            Image(systemName: "triangle.fill")
                .font(.system(size: 10))
                .foregroundStyle(category.color)
                .rotationEffect(.degrees(180))
                .offset(y: -3)
        }
        .animation(.snappy, value: selected)
    }
}

/// Tarjeta inferior del gasto seleccionado, con acceso a su detalle.
private struct MapCard: View {
    let expense: Expense
    let onOpen: () -> Void
    let onClose: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .top, spacing: 12) {
                CategoryBadge(category: expense.category)
                VStack(alignment: .leading, spacing: 2) {
                    Text(verbatim: expense.concept)
                        .font(.headline)
                    Text(verbatim: "\(expense.category.title) · \(Formatters.day(expense.date))")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    if let place = expense.placeName, !place.isEmpty {
                        Text(verbatim: place)
                            .font(.caption)
                            .foregroundStyle(.secondary)
                            .lineLimit(1)
                    }
                }
                Spacer()
                Button(action: onClose) {
                    Image(systemName: "xmark.circle.fill")
                        .font(.title3)
                        .foregroundStyle(.secondary)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Text("Close"))
            }
            HStack {
                VStack(alignment: .leading) {
                    Text(verbatim: Formatters.money(expense.amount, currency: expense.currency))
                        .font(.title3.bold().monospacedDigit())
                    if let converted = expense.amountInBase, expense.isConverted {
                        if expense.currency != expense.baseCurrency {
                            Text(verbatim: "≈ " + Formatters.money(converted, currency: expense.baseCurrency))
                                .font(.caption.monospacedDigit())
                                .foregroundStyle(.secondary)
                        }
                    } else {
                        PendingBadge()
                    }
                }
                Spacer()
                Button(action: onOpen) {
                    Label("See details", systemImage: "chevron.right")
                }
                .buttonStyle(.borderedProminent)
            }
        }
        .padding()
        .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 16))
        .shadow(radius: 6)
    }
}

extension Expense {
    /// Coordenadas para MapKit (solo se usa con gastos que tienen ubicación).
    var mapCoordinate: CLLocationCoordinate2D {
        CLLocationCoordinate2D(latitude: latitude ?? 0, longitude: longitude ?? 0)
    }
}
