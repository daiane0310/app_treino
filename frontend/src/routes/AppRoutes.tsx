import { Navigate, Route, Routes } from 'react-router-dom'
import PageLoader from '../components/feedback/PageLoader'
import { useAuth } from '../hooks/useAuth'
import PersonalLayout from '../layouts/PersonalLayout'
import AdminLayout from '../pages/admin/AdminLayout'
import AdminInicio from '../pages/admin/AdminInicio'
import { AdminUsuarios, AdminUsuarioDetalhe, AdminUsuarioNovo } from '../pages/admin/AdminUsuarios'
import AdminVinculos from '../pages/admin/AdminVinculos'
import AdminExercicios from '../pages/admin/AdminExercicios'
import AlunoLayout from '../layouts/AlunoLayout'
import { AlunoInicio, AlunoHistorico, AlunoEvolucao, AlunoResultado } from '../pages/aluno/AlunoAcompanhamento'
import AlunoTreinosPage from '../pages/aluno/AlunoTreinosPage'
import AlunoTreinoPage from '../pages/aluno/AlunoTreinoPage'
import AlunoExecucaoPage from '../pages/aluno/AlunoExecucaoPage'
import LoginPage from '../pages/auth/LoginPage'
import AcessoConta from '../pages/auth/AcessoConta'
import ForbiddenPage from '../pages/errors/ForbiddenPage'
import NotFoundPage from '../pages/errors/NotFoundPage'
import PersonalAlunoPage from '../pages/personal/PersonalAlunoPage'
import PersonalAlunosPage from '../pages/personal/PersonalAlunosPage'
import PersonalHomePage from '../pages/personal/PersonalHomePage'
import { PersonalAcompanhamento, PersonalResultado } from '../pages/personal/PersonalAcompanhamento'
import PersonalFichaPage from '../pages/personal/PersonalFichaPage'
import PersonalTreinoPage from '../pages/personal/PersonalTreinoPage'
import CatalogoPersonal from '../pages/personal/CatalogoPersonal'
import ModelosFicha from '../pages/personal/ModelosFicha'
import ProtectedRoute from './ProtectedRoute'
import PublicOnlyRoute from './PublicOnlyRoute'
import RoleRoute from './RoleRoute'
import { getHomePath } from './routeUtils'

function RootRedirect() {
  const { isAuthenticated, isInitializing, usuario } = useAuth()

  if (isInitializing) {
    return <PageLoader />
  }

  if (isAuthenticated && usuario) {
    return <Navigate to={getHomePath(usuario.tipo)} replace />
  }

  return <Navigate to="/login" replace />
}

function AppRoutes() {
  return (
    <Routes>
      <Route path="/" element={<RootRedirect />} />

      <Route element={<PublicOnlyRoute />}>
        <Route path="/login" element={<LoginPage />} />
      </Route>

      <Route path="/esqueci-minha-senha" element={<AcessoConta key="recuperacao" modo="recuperacao" />} />
      <Route path="/primeiro-acesso" element={<AcessoConta key="convite" modo="primeiro-acesso" />} />
      <Route path="/redefinir-senha" element={<AcessoConta key="redefinir" modo="redefinir-senha" />} />

      <Route element={<ProtectedRoute />}>
        <Route element={<RoleRoute roles={['PERSONAL']} />}>
          <Route path="/personal" element={<PersonalLayout />}>
            <Route index element={<PersonalHomePage />} />
            <Route path="alunos" element={<PersonalAlunosPage />} />
            <Route path="exercicios" element={<CatalogoPersonal />} />
            <Route path="modelos" element={<ModelosFicha base="/personal/modelos" />} />
            <Route path="modelos/novo" element={<PersonalFichaPage modelos="/personal/modelos" />} />
            <Route path="modelos/:modeloId" element={<PersonalFichaPage modelos="/personal/modelos" />} />
            <Route
              path="alunos/:alunoId"
              element={<PersonalAlunoPage />}
            />
            <Route path="alunos/:alunoId/historico" element={<PersonalAcompanhamento />} />
            <Route path="alunos/:alunoId/evolucao" element={<PersonalAcompanhamento evolucao />} />
            <Route path="alunos/:alunoId/treinos/novo" element={<PersonalFichaPage />} />
            <Route path="alunos/:alunoId/treinos/:treinoId/ficha" element={<PersonalFichaPage />} />
            <Route path="resultados/:execucaoId" element={<PersonalResultado />} />
            <Route
              path="alunos/:alunoId/treinos/:treinoId"
              element={<PersonalTreinoPage />}
            />
          </Route>
        </Route>
        <Route element={<RoleRoute roles={['ALUNO']} />}>
          <Route path="/aluno" element={<AlunoLayout />}>
            <Route index element={<AlunoInicio />} />
            <Route path="treinos" element={<AlunoTreinosPage />} />
            <Route path="historico" element={<AlunoHistorico />} />
            <Route path="historico/:execucaoId" element={<AlunoResultado />} />
            <Route path="evolucao" element={<AlunoEvolucao />} />
            <Route path="treinos/:treinoId" element={<AlunoTreinoPage />} />
            <Route path="execucoes/:execucaoId" element={<AlunoExecucaoPage />} />
          </Route>
        </Route>
        <Route element={<RoleRoute roles={['ADMIN']} />}>
          <Route path="/admin" element={<AdminLayout />}>
            <Route index element={<AdminInicio />} />
            <Route path="usuarios" element={<AdminUsuarios />} />
            <Route path="usuarios/novo" element={<AdminUsuarioNovo />} />
            <Route path="usuarios/:id" element={<AdminUsuarioDetalhe />} />
            <Route path="vinculos" element={<AdminVinculos />} />
            <Route path="exercicios" element={<AdminExercicios />} />
            <Route path="modelos" element={<ModelosFicha base="/admin/modelos" />} />
            <Route path="modelos/novo" element={<PersonalFichaPage modelos="/admin/modelos" />} />
            <Route path="modelos/:modeloId" element={<PersonalFichaPage modelos="/admin/modelos" />} />
          </Route>
        </Route>
      </Route>

      <Route path="/403" element={<ForbiddenPage />} />
      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  )
}

export default AppRoutes
