import { Navigate, Route, Routes } from 'react-router-dom'
import { ScenarioControlPage } from './ScenarioControlPage'

function App() {
  return (
    <Routes>
      <Route path="/scenario-control" element={<ScenarioControlPage />} />
      <Route path="*" element={<Navigate to="/scenario-control" replace />} />
    </Routes>
  )
}

export default App
