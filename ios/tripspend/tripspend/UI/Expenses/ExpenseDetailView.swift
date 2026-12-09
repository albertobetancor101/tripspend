import MapKit
import SwiftUI

/// Detalle de un gasto. Se abre desde la lista y desde la tarjeta del mapa.
struct ExpenseDetailView: View {

    let container: AppContainer
    @State private var viewModel: ExpenseDetailViewModel
    @State private var showingEdit = false
    @State private var confirmingDelete = false
    @Environment(\.dismiss) private var dismiss

    init(container: AppContainer, id: UUID) {
        self.container = container
        _viewModel = State(initialValue: container.makeDetailViewModel(id: id))
    }

    var body: some View {
        Group {
            if let expense = viewModel.expense {
                details(expense)
            } else if viewModel.notFound {
                ContentUnavailableView("This expense no longer exists.", systemImage: "questionmark.folder")
            } else {
                ProgressView()
            }
        }
        .navigationTitle(Text("Expense details"))
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button("Edit") { showingEdit = true }
                    .disabled(viewModel.expense == nil)
            }
        }
        .sheet(isPresented: $showingEdit) {
            ExpenseFormView(viewModel: container.makeFormViewModel(editing: viewModel.id)) { message in
                viewModel.message = message
            }
        }
        .confirmationDialog(
            Text("Delete the expense?"),
            isPresented: $confirmingDelete,
            titleVisibility: .visible
        ) {
            Button("Delete", role: .destructive) {
                if viewModel.delete() { dismiss() }
            }
        } message: {
            Text("“\(viewModel.expense?.concept ?? "")” will be permanently deleted.")
        }
        .alert(
            Text(viewModel.message ?? ""),
            isPresented: Binding(
                get: { viewModel.message != nil },
                set: { if !$0 { viewModel.message = nil } }
            )
        ) {
            Button("OK", role: .cancel) {}
        }
        .task(id: viewModel.changes.revision) { viewModel.load() }
    }

    private func details(_ expense: Expense) -> some View {
        List {
            Section {
                HStack(spacing: 16) {
                    CategoryBadge(category: expense.category, size: 52)
                    VStack(alignment: .leading, spacing: 4) {
                        Text(verbatim: expense.concept)
                            .font(.title3.bold())
                        Text(verbatim: Formatters.money(expense.amount, currency: expense.currency))
                            .font(.title2.monospacedDigit())
                    }
                }
                .padding(.vertical, 4)
                .accessibilityElement(children: .combine)
            }

            Section {
                if expense.isConverted, let converted = expense.amountInBase {
                    LabeledContent {
                        Text(verbatim: Formatters.money(converted, currency: expense.baseCurrency))
                    } label: {
                        Text("Amount in \(expense.baseCurrency)")
                    }
                    if let rate = expense.rate {
                        LabeledContent {
                            Text(verbatim: "1 \(expense.currency) = \(Formatters.rate(rate)) \(expense.baseCurrency)")
                        } label: {
                            Text("Applied rate")
                        }
                    }
                    if let rateDate = expense.rateDate {
                        LabeledContent {
                            Text(verbatim: Formatters.day(rateDate))
                        } label: {
                            Text("Rate date")
                        }
                    }
                    LabeledContent {
                        Text("Converted")
                    } label: {
                        Text("Status")
                    }
                } else {
                    LabeledContent {
                        PendingBadge()
                    } label: {
                        Text("Status")
                    }
                    Text("This expense is not added to the total until it is converted.")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                    Button {
                        Task { await viewModel.convertNow() }
                    } label: {
                        if viewModel.isConverting {
                            HStack {
                                ProgressView()
                                Text("Converting…")
                            }
                        } else {
                            Label("Convert now", systemImage: "arrow.triangle.2.circlepath")
                        }
                    }
                    .disabled(viewModel.isConverting)
                }
            } header: {
                Text("Conversion")
            }

            Section {
                LabeledContent {
                    Text(verbatim: Formatters.day(expense.date))
                } label: {
                    Text("Date")
                }
                LabeledContent {
                    Label {
                        Text(verbatim: expense.category.title)
                    } icon: {
                        Image(systemName: expense.category.systemImage)
                    }
                } label: {
                    Text("Category")
                }
                LabeledContent {
                    if let place = expense.placeName, !place.isEmpty {
                        Text(verbatim: place)
                    } else {
                        Text("Not specified")
                    }
                } label: {
                    Text("Place")
                }
            }

            if let coordinates = expense.coordinates {
                Section {
                    Map(initialPosition: .region(MKCoordinateRegion(
                        center: CLLocationCoordinate2D(latitude: coordinates.latitude, longitude: coordinates.longitude),
                        latitudinalMeters: 800,
                        longitudinalMeters: 800
                    ))) {
                        Marker(expense.concept, systemImage: expense.category.systemImage,
                               coordinate: CLLocationCoordinate2D(latitude: coordinates.latitude,
                                                                  longitude: coordinates.longitude))
                            .tint(expense.category.color)
                    }
                    .frame(height: 180)
                    .listRowInsets(EdgeInsets())
                    .accessibilityHidden(true)

                    LabeledContent {
                        Text(verbatim: "\(Formatters.coordinate(coordinates.latitude)), \(Formatters.coordinate(coordinates.longitude))")
                    } label: {
                        Text("Coordinates")
                    }
                } header: {
                    Text("Location")
                }
            }

            Section {
                Button("Delete", role: .destructive) { confirmingDelete = true }
            }
        }
    }
}
