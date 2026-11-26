import React, { useCallback, useEffect, useState } from 'react';
import { Alert, Card, Col, Input, Row, Select, Space, Statistic, Table, Typography } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import { AcademicSummary, GradeHistoryItem, studentAcademicApi } from '../../services/api';

const AcademicHistoryPage: React.FC = () => {
  const [summary,setSummary]=useState<AcademicSummary>();
  const [rows,setRows]=useState<GradeHistoryItem[]>([]);
  const [loading,setLoading]=useState(false);
  const [keyword,setKeyword]=useState('');const [semesterFilter,setSemesterFilter]=useState<string>();const [resultFilter,setResultFilter]=useState('ALL');
  const refresh=useCallback(async()=>{setLoading(true);try{const [s,h]=await Promise.all([studentAcademicApi.getSummary(),studentAcademicApi.getHistory()]);setSummary(s);setRows(h);}catch{/* Axios interceptor shows the server error. */}finally{setLoading(false);}},[]);
  useEffect(()=>{void refresh();},[refresh]);
  const columns:ColumnsType<GradeHistoryItem>=[
    {title:'Mã học phần',dataIndex:'subjectCode'}, {title:'Tên học phần',dataIndex:'subjectName'}, {title:'Số TC',dataIndex:'credits',width:85},
    {title:'Học kỳ',dataIndex:'semesterLabel'}, {title:'Lần học',dataIndex:'attemptNo',width:85},
    {title:'QT (40%)',dataIndex:'processGrade',width:100}, {title:'Thi (60%)',dataIndex:'examGrade',width:100},
    {title:'Điểm 10',dataIndex:'grade10',width:90}, {title:'Điểm 4',dataIndex:'grade4',width:85},
    {title:'Điểm chữ',dataIndex:'letterGrade',width:90}, {title:'Kết quả',key:'result',width:100,render:(_,r)=><span style={{color:r.passed?'#15803d':'#b91c1c'}}>{r.passed?'Đạt':'Chưa đạt'}</span>},
  ];
  const visibleRows=rows.filter(r=>(!keyword.trim()||`${r.subjectCode} ${r.subjectName}`.toLocaleLowerCase('vi').includes(keyword.trim().toLocaleLowerCase('vi')))&&(!semesterFilter||r.semesterLabel===semesterFilter)&&(resultFilter==='ALL'||r.passed===(resultFilter==='PASSED')));
  return <div><Row justify="space-between" align="middle" style={{marginBottom:16}}><Col><Typography.Title level={3} style={{margin:0}}>Lịch sử học tập</Typography.Title><Typography.Text type="secondary">Điểm và tín chỉ tích lũy theo các lần học</Typography.Text></Col></Row>
    <Alert type="info" showIcon style={{marginBottom:16}} message="CPA được tính theo lần học mới nhất của từng học phần, cùng quy tắc với ứng dụng Swing." />
    <Row gutter={[16,16]} style={{marginBottom:16}}>
      <Col xs={24} sm={12} lg={6}><Card><Statistic title="Tín chỉ tích lũy" value={summary?.accumulatedCredits ?? 0} /></Card></Col>
      <Col xs={24} sm={12} lg={6}><Card><Statistic title="CPA hệ 10" value={summary?.cpa10 ?? 0} precision={2} suffix="/ 10" /></Card></Col>
      <Col xs={24} sm={12} lg={6}><Card><Statistic title="CPA hệ 4" value={summary?.cpa4 ?? 0} precision={2} suffix="/ 4" /></Card></Col>
      <Col xs={24} sm={12} lg={6}><Card><Statistic title="Môn chưa đạt" value={summary?.failedSubjectsCount ?? 0} suffix={<span style={{fontSize:14}}>{summary?.classification ? `· ${summary.classification}` : ''}</span>} /></Card></Col>
    </Row>
    <Card title="Chi tiết kết quả học tập"><Space wrap style={{marginBottom:12}}><Input.Search allowClear value={keyword} onChange={e=>setKeyword(e.target.value)} placeholder="Tìm mã hoặc tên học phần" style={{width:280}}/><Select allowClear showSearch optionFilterProp="label" value={semesterFilter} onChange={setSemesterFilter} placeholder="Tất cả học kỳ" style={{width:200}} options={[...new Set(rows.map(r=>r.semesterLabel).filter(Boolean))].map(v=>({value:v,label:v}))}/><Select value={resultFilter} onChange={setResultFilter} style={{width:160}} options={[{value:'ALL',label:'Mọi kết quả'},{value:'PASSED',label:'Đạt'},{value:'FAILED',label:'Chưa đạt'}]}/></Space><Table size="small" scroll={{x:1100}} rowKey={(r)=>`${r.subjectCode}-${r.semesterLabel}-${r.attemptNo}`} columns={columns} dataSource={visibleRows} loading={loading} pagination={{pageSize:15,showSizeChanger:true}} locale={{emptyText:rows.length?'Không có kết quả khớp bộ lọc.':'Chưa có lịch sử học tập.'}} /></Card>
  </div>;
};

export default AcademicHistoryPage;
