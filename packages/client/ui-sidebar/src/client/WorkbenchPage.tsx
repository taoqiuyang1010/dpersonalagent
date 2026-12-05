import { useEffect, useMemo, useState } from 'react'
import css from './WorkbenchPage.module.css'

interface TrendPoint { weekStart: string; questions: number; feedback: number; misses: number }
interface DepartmentUsage { name: string; questions: number; users: number }
interface QuestionUsage { text: string; count: number }
interface WorkbenchData {
  summary: {
    documents: number
    documentsDelta: number | null
    questions: number
    questionsDelta: number | null
    feedbackCount: number
    usefulRate: number | null
  }
  trend: TrendPoint[]
  departments: DepartmentUsage[]
  questions: QuestionUsage[]
}
interface WorkbenchApi { load(from: string, to: string): Promise<unknown> }

function api(): WorkbenchApi | undefined {
  return (globalThis as { deepersonalDesktop?: { workbench?: WorkbenchApi } }).deepersonalDesktop?.workbench
}
function iso(date: Date): string {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}
function addDays(date: Date, days: number): Date {
  const next = new Date(date)
  next.setDate(next.getDate() + days)
  return next
}
function weekLabel(value: string): string {
  const start = new Date(`${value}T00:00:00`)
  const end = addDays(start, 6)
  return `${String(start.getMonth() + 1).padStart(2, '0')}/${String(start.getDate()).padStart(2, '0')}–${String(end.getMonth() + 1).padStart(2, '0')}/${String(end.getDate()).padStart(2, '0')}`
}
function delta(value: number | null): string {
  if (value === null) return '—'
  return `${value >= 0 ? '+' : ''}${value.toFixed(1)}%`
}

/** Personal workbench for the signed-in Desktop account. */
export function WorkbenchPage({ onClose }: { onClose: () => void }) {
  const today = new Date()
  const [from, setFrom] = useState(iso(addDays(today, -6)))
  const [to, setTo] = useState(iso(today))
  const [data, setData] = useState<WorkbenchData>()
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const load = (nextFrom = from, nextTo = to): void => {
    const bridge = api()
    if (bridge === undefined) { setError('当前客户端不支持工作台'); setLoading(false); return }
    setLoading(true)
    setError('')
    void bridge.load(nextFrom, nextTo).then((value) => {
      setData(value as WorkbenchData)
    }).catch((reason: unknown) => {
      setError(reason instanceof Error ? reason.message : '工作台加载失败')
    }).finally(() => { setLoading(false) })
  }
  useEffect(() => { load() }, []) // eslint-disable-line react-hooks/exhaustive-deps
  const maxTrend = useMemo(() => Math.max(1, ...(data?.trend ?? []).map(point => point.questions)), [data])
  const preset = (days: number): void => {
    const nextFrom = iso(addDays(new Date(), -days + 1))
    const nextTo = iso(new Date())
    setFrom(nextFrom)
    setTo(nextTo)
    load(nextFrom, nextTo)
  }
  return <div className={css.root}>
    <div className={css.topbar}>
      <button type="button" className={css.back} onClick={onClose}>‹ 返回</button>
      <span className={css.path}>工作台</span>
      <div className={css.actions}>
        <button type="button" className={css.preset} onClick={() => preset(7)}>最近7天</button>
        <button type="button" className={css.preset} onClick={() => preset(30)}>最近30天</button>
        <button type="button" className={css.refresh} onClick={() => load()}>刷新</button>
        <button type="button" className={css.close} onClick={onClose} aria-label="关闭工作台">×</button>
      </div>
    </div>
    <div className={css.page}>
      {error !== '' && <div className={css.error}>{error}</div>}
      {loading && data === undefined && <div className={css.empty}>正在加载工作台…</div>}
      {data !== undefined && <>
        <div className={css.kpis}>
          <div className={css.kpi}><span>知识库文档</span><b>{data.summary.documents}</b><small>{delta(data.summary.documentsDelta)} 较上期</small></div>
          <div className={css.kpi}><span>问答数量</span><b>{data.summary.questions.toLocaleString()}</b><small>{delta(data.summary.questionsDelta)} 较上期</small></div>
          <div className={css.kpi}><span>本期评价</span><b>{data.summary.feedbackCount}</b><small>共 {data.summary.feedbackCount} 条</small></div>
          <div className={css.kpi}><span>回答有用率</span><b>{data.summary.usefulRate === null ? '—' : `${data.summary.usefulRate.toFixed(1)}%`}</b><small>{data.summary.feedbackCount ? `基于 ${data.summary.feedbackCount} 条评价` : '暂无评价'}</small></div>
        </div>
        <div className={css.card}>
          <div className={css.cardHead}><b>问答趋势</b><span>近 8 周问答、评价与未命中知识库次数</span></div>
          <div className={css.chart}>
            <div className={css.bars}>{data.trend.map(point => <div className={css.group} key={point.weekStart}>
              <i className={css.questionBar} style={{ height: `${Math.max(1, point.questions / maxTrend * 100)}%` }} />
              <i className={css.feedbackBar} style={{ height: `${Math.max(1, point.feedback / maxTrend * 100)}%` }} />
              <i className={css.missBar} style={{ height: `${Math.max(1, point.misses / maxTrend * 100)}%` }} />
              <span>{weekLabel(point.weekStart)}</span>
            </div>)}</div>
            <div className={css.legend}><span>问答数量</span><span>评价数量</span><span>未命中知识库</span></div>
          </div>
        </div>
        <div className={css.bottom}>
          <div className={css.card}><div className={css.cardHead}><b>我的部门使用</b><span>当前账号问答所属部门</span></div>
            {data.departments.length === 0 ? <div className={css.empty}>暂无部门问答记录。</div> : data.departments.map((item, index) => <div className={css.row} key={item.name}><em>{index + 1}</em><span>{item.name}</span><b>{item.questions} 问答 · {item.users} 人</b></div>)}
          </div>
          <div className={css.card}><div className={css.cardHead}><b>我的高频问题</b><span>当前周期内重复次数最高</span></div>
            {data.questions.length === 0 ? <div className={css.empty}>暂无问答记录。</div> : data.questions.map(item => <div className={css.question} key={item.text}><span>{item.text}</span><b>{item.count} 次</b></div>)}
          </div>
        </div>
      </>}
    </div>
  </div>
}
