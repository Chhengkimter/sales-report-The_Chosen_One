# Platform Mapping Report: JavaFX to Android Jetpack & WPF

## 1. Component Mapping Table

| ReportViewModel Member | Android Jetpack (Kotlin) | Microsoft WPF (C#) |
| :--- | :--- | :--- |
| **`ReportViewModel` class** | `androidx.lifecycle.ViewModel` | `INotifyPropertyChanged` / BaseViewModel |
| **Input/Output Properties** | `StateFlow<T>` or `LiveData<T>` | `INotifyPropertyChanged` properties |
| **Collections (`summaries`, `products`)** | `StateFlow<List<T>>` or `ListState` | `ObservableCollection<T>` |
| **Commands (`generate`, `cancel`)** | `kotlinx.coroutines.Job` / lambdas | `ICommand` (RelayCommand) |
| **Background Jobs (`BackgroundJobs`)** | `viewModelScope.launch` / Coroutines | `async` / `await` tasks |

## 2. Portability Limitations
While core validation logic, business rules, and summary calculations carry over seamlessly across platforms, the following aspects do not transfer directly:
1. **Binding Mechanisms:** JavaFX property bindings and bidirectional listeners differ significantly from Android's declarative Composable state or WPF's XAML binding markup syntax.
2. **Lifecycle Management:** Android ViewModels survive configuration changes (like screen rotation) via ViewModelProviders, whereas desktop frameworks manage window lifecycles manually.
3. **Concurrency Dispatchers:** JavaFX requires UI thread updates via `Platform.runLater()`, whereas Android uses `Dispatchers.Main` and WPF uses `Dispatcher.Invoke()`.