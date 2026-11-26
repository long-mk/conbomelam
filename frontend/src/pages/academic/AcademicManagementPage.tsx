import React, { useCallback, useEffect, useState } from 'react';
import { Alert, Button, Card, DatePicker, Form, Input, InputNumber, Modal, Select, Space, Table, Tabs, Tag, message, Popconfirm } from 'antd';
import { PlusOutlined, ReloadOutlined } from '@ant-design/icons';
import { academicAdminApi } from '../../services/api';
import { useNavigate } from 'react-router-dom';

type Row = Record<string, any>;
type Choice = { id: number; label: string };
const statusColor: Record<string,string> = { OPEN:'green', IN_PROGRESS:'blue', COMPLETED:'default', ARCHIVED:'default', PLANNED:'orange', CLOSED:'default', DRAFT:'orange' };
const formatDateTime=(value:string)=>new Date(value).toLocaleString('vi-VN',{dateStyle:'short',timeStyle:'short'});

const AcademicManagementPage: React.FC = () => {
  const navigate=useNavigate();
  const [tab,setTab]=useState('sections');
  const [rows,setRows]=useState<Row[]>([]);
  const [semesters,setSemesters]=useState<Row[]>([]);
  const [choices,setChoices]=useState<Record<string,Choice[]>>({});
  const [modalOpen,setModalOpen]=useState(false);
  const [loading,setLoading]=useState(false);
  const [form]=Form.useForm();
  const [scheduleForm]=Form.useForm();
  const [selectedSection,setSelectedSection]=useState<Row|null>(null);
  const [scheduleRows,setScheduleRows]=useState<Row[]>([]);
  const [scheduleOpen,setScheduleOpen]=useState(false);
  const [cancelOpen,setCancelOpen]=useState(false);
  const [cancelReason,setCancelReason]=useState('');
  const [search,setSearch]=useState('');
  const [underEnrolled,setUnderEnrolled]=useState(false);
  const [sectionSemesterFilter,setSectionSemesterFilter]=useState<number|undefined>();
  const [showSemesterArchive,setShowSemesterArchive]=useState(false);
  const [showSectionArchive,setShowSectionArchive]=useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const sems = await academicAdminApi.semesters(); setSemesters(sems);
      const data = tab==='semesters' ? sems : tab==='periods' ? await academicAdminApi.periods() : await academicAdminApi.sections();
      setRows(data);
      if (tab==='sections' && !choices.subjects) {
        const [subjects,teachers,rooms,majors]=await Promise.all(['subjects','teachers','rooms','majors'].map((x)=>academicAdminApi.choices(x as 'subjects'|'teachers'|'rooms'|'majors')));
        setChoices({subjects,teachers,rooms,majors});
      }
    } catch { /* API interceptor shows the server error; keep the screen usable. */ }
    finally { setLoading(false); }
  },[tab,choices.subjects]);
  useEffect(()=>{void load();},[load]);

  const openCreate=()=>{form.resetFields(); if(tab==='sections') form.setFieldsValue({minStudents:10,maxStudents:40}); setModalOpen(true);};
  const submit=async(values:Row)=>{
    try {
      if(tab==='semesters') await academicAdminApi.createSemester({...values,startDate:values.dates[0].format('YYYY-MM-DD'),endDate:values.dates[1].format('YYYY-MM-DD')});
      if(tab==='periods') await academicAdminApi.createPeriod({...values,semesterId:Number(values.semesterId),startTime:values.times[0].format('YYYY-MM-DDTHH:mm:ss'),endTime:values.times[1].format('YYYY-MM-DDTHH:mm:ss')});
      if(tab==='sections') await academicAdminApi.createSection({...values,semesterId:Number(values.semesterId),subjectId:Number(values.subjectId),teacherId:values.teacherId?Number(values.teacherId):null,restrictedMajorId:values.restrictedMajorId?Number(values.restrictedMajorId):null});
      message.success('Đã lưu dữ liệu.');setModalOpen(false);await load();
    } catch { /* API interceptor shows the validation or server error. */ }
  };
  const changeStatus=async(record:Row, status:string)=>{try{if(tab==='semesters')await academicAdminApi.setSemesterStatus(record.semesterId,status);else await academicAdminApi.setPeriodStatus(record.periodId,status);message.success('Đã cập nhật trạng thái.');await load();}catch{/* surfaced globally */}};
  const openSection=async(id:number)=>{try{await academicAdminApi.openSection(id);message.success('Đã mở lớp học phần cho đăng ký.');await load();}catch{/* surfaced globally */}};
  const selectSection=async(row:Row|null)=>{setSelectedSection(row);if(!row){setScheduleRows([]);return;}try{setScheduleRows(await academicAdminApi.schedules(row.sectionId));}catch{setScheduleRows([]);}};
  const addSchedule=async(values:Row)=>{if(!selectedSection)return;try{await academicAdminApi.addSchedule(selectedSection.sectionId,{...values,roomId:values.roomId?Number(values.roomId):null});message.success('Đã thêm lịch học.');setScheduleOpen(false);scheduleForm.resetFields();await selectSection(selectedSection);await load();}catch{/* global */}};
  const removeSchedule=async(scheduleId:number)=>{if(!selectedSection)return;try{await academicAdminApi.removeSchedule(selectedSection.sectionId,scheduleId);message.success('Đã xóa lịch học.');await selectSection(selectedSection);await load();}catch{/* global */}};
  const lockSection=async(id:number)=>{try{await academicAdminApi.lockSection(id);message.success('Đã khóa lớp học phần.');await load();}catch{/* global */}};
  const cancelSection=async()=>{if(!selectedSection||!cancelReason.trim())return;try{const count=await academicAdminApi.cancelSection(selectedSection.sectionId,cancelReason.trim());message.success(`Đã hủy lớp và giải phóng ${count} lượt đăng ký.`);setCancelOpen(false);setCancelReason('');await load();await selectSection(null);}catch{/* global */}};

  const visibleRows=tab==='sections'?rows.filter(r=>(showSectionArchive?['COMPLETED','CANCELLED'].includes(r.sectionStatus):!['COMPLETED','CANCELLED'].includes(r.sectionStatus))&&(!search.trim()||`${r.sectionCode} ${r.subjectCode} ${r.subjectName}`.toLocaleLowerCase().includes(search.trim().toLocaleLowerCase()))&&(!sectionSemesterFilter||r.semesterId===sectionSemesterFilter)&&(!underEnrolled||(['OPEN','LOCKED'].includes(r.sectionStatus)&&r.currentStudents<r.minStudents))):tab==='semesters'?rows.filter(r=>showSemesterArchive?r.status==='ARCHIVED':r.status!=='ARCHIVED'):rows;
  const archivedSemesterCount=semesters.filter(s=>s.status==='ARCHIVED').length;
  const archivedSectionCount=rows.filter(r=>['COMPLETED','CANCELLED'].includes(r.sectionStatus)).length;

  const columns = tab==='semesters' ? [
    {title:'Năm học',dataIndex:'academicYear',width:120},{title:'Học kỳ',dataIndex:'semesterName',width:150},{title:'Thời gian',render:(_:unknown,r:Row)=>`${r.startDate} – ${r.endDate}`,width:220},{title:'Tín chỉ',render:(_:unknown,r:Row)=>`${r.minCredits}–${r.maxCredits}`,width:100},{title:'Trạng thái',dataIndex:'status',render:(v:string)=><Tag color={statusColor[v]}>{v}</Tag>,width:130},{title:'Thao tác',render:(_:unknown,r:Row)=><Space>{r.status==='PLANNED'&&<Button size="small" onClick={()=>void changeStatus(r,'OPEN')}>Mở học kỳ</Button>}{r.status==='OPEN'&&<Button size="small" onClick={()=>void changeStatus(r,'IN_PROGRESS')}>Bắt đầu</Button>}{r.status==='IN_PROGRESS'&&<Button size="small" onClick={()=>void changeStatus(r,'COMPLETED')}>Kết thúc</Button>}{r.status==='ARCHIVED'?<Popconfirm title="Khôi phục học kỳ này?" description="Học kỳ đã qua sẽ khôi phục ở trạng thái Đã kết thúc; học kỳ còn thời gian sẽ ở trạng thái Đã lên kế hoạch." onConfirm={()=>void changeStatus(r,'RESTORE')} okText="Khôi phục" cancelText="Hủy"><Button size="small">Khôi phục</Button></Popconfirm>:['PLANNED','COMPLETED'].includes(r.status)&&<Popconfirm title="Đưa học kỳ vào kho lưu trữ?" description="Chỉ lưu trữ học kỳ đã lên kế hoạch hoặc đã kết thúc." onConfirm={()=>void changeStatus(r,'ARCHIVED')} okText="Lưu trữ" cancelText="Hủy"><Button size="small">Lưu trữ</Button></Popconfirm>}</Space>,width:280},
  ] : tab==='periods' ? [
    {title:'Học kỳ',dataIndex:'semesterLabel',width:210},{title:'Đợt đăng ký',dataIndex:'periodName',width:190},{title:'Giai đoạn',dataIndex:'phaseType',width:140},{title:'Thời gian mở',render:(_:unknown,r:Row)=>`${formatDateTime(r.startTime)} – ${formatDateTime(r.endTime)}`,width:290},{title:'Tín chỉ',render:(_:unknown,r:Row)=>`${r.minCredits}–${r.maxCredits}`,width:100},{title:'Trạng thái',dataIndex:'status',render:(v:string)=><Tag color={statusColor[v]}>{v}</Tag>,width:120},{title:'Thao tác',render:(_:unknown,r:Row)=><Space>{['PLANNED','CLOSED'].includes(r.status)&&<Button size="small" onClick={()=>void changeStatus(r,'OPEN')}>Mở đợt</Button>}{r.status==='OPEN'&&<Button size="small" onClick={()=>void changeStatus(r,'CLOSED')}>Đóng đợt</Button>}</Space>,width:160},
  ] : [
    {title:'Mã lớp',dataIndex:'sectionCode',width:130},{title:'Học phần',render:(_:unknown,r:Row)=><>{r.subjectCode} — {r.subjectName}</>,width:280},{title:'Học kỳ',dataIndex:'semesterLabel',width:180},{title:'Giảng viên',dataIndex:'teacherName',width:180},{title:'Sĩ số',render:(_:unknown,r:Row)=>`${r.currentStudents}/${r.maxStudents} (tối thiểu ${r.minStudents})`,width:190},{title:'Lịch',dataIndex:'scheduleCount',width:80},{title:'Trạng thái',dataIndex:'sectionStatus',render:(v:string)=><Tag color={statusColor[v]}>{v}</Tag>,width:120},{title:'Thao tác',render:(_:unknown,r:Row)=><Space>{['DRAFT','LOCKED'].includes(r.sectionStatus)&&<Button size="small" type="primary" disabled={!r.scheduleCount} onClick={()=>void openSection(r.sectionId)}>Mở lớp</Button>}{r.sectionStatus==='OPEN'&&<Button size="small" onClick={()=>void lockSection(r.sectionId)}>Khóa lớp</Button>}{!['CANCELLED','COMPLETED'].includes(r.sectionStatus)&&<Button size="small" danger onClick={()=>{setSelectedSection(r);setCancelReason('');setCancelOpen(true);}}>Hủy lớp</Button>}</Space>,width:250},
  ];
  const title=tab==='semesters'?'Quản lý học kỳ':tab==='periods'?'Đợt đăng ký học phần':'Lớp học phần & lịch học';

  return <Card title={title} extra={<Space>{tab==='semesters'&&<Button onClick={()=>setShowSemesterArchive(v=>!v)}>{showSemesterArchive?'Quay lại học kỳ':`Kho lưu trữ (${archivedSemesterCount})`}</Button>}{tab==='sections'&&<Button onClick={()=>{setShowSectionArchive(v=>!v);setUnderEnrolled(false);void selectSection(null);}}>{showSectionArchive?'Quay lại lớp đang vận hành':`Kho lưu trữ (${archivedSectionCount})`}</Button>}<Button onClick={()=>navigate('/academic/catalog')}>Khoa/ngành/học phần</Button><Button onClick={()=>navigate('/academic/rules')}>Tiên quyết & chương trình</Button><Button icon={<ReloadOutlined/>} onClick={()=>void load()}>Làm mới</Button>{!(tab==='semesters'&&showSemesterArchive)&&<Button type="primary" icon={<PlusOutlined/>} onClick={openCreate}>{tab==='semesters'?'Tạo học kỳ':tab==='periods'?'Tạo đợt đăng ký':'Tạo lớp học phần'}</Button>}</Space>}>
    <Alert type="info" showIcon style={{marginBottom:16}} message="Dữ liệu được lưu trực tiếp vào CSDL. Lớp mới ở trạng thái Nháp; chỉ mở đăng ký khi lịch và sức chứa phòng hợp lệ." />
    <Tabs activeKey={tab} onChange={setTab} items={[{key:'sections',label:'Lớp học phần'},{key:'periods',label:'Đợt đăng ký'},{key:'semesters',label:'Học kỳ'}]} />
    {tab==='sections'&&<Space wrap style={{marginBottom:12}}><Input.Search value={search} onChange={e=>setSearch(e.target.value)} onSearch={setSearch} placeholder="Mã lớp hoặc tên học phần" style={{width:300}}/><Select allowClear placeholder="Tất cả học kỳ" style={{width:220}} value={sectionSemesterFilter} onChange={setSectionSemesterFilter} options={semesters.map(s=>({value:s.semesterId,label:`${s.semesterName} (${s.academicYear})`}))}/><Select value={underEnrolled?'UNDER':'ALL'} style={{width:220}} onChange={v=>setUnderEnrolled(v==='UNDER')} options={[{value:'ALL',label:'Tất cả sĩ số'},{value:'UNDER',label:'Lọc thiếu sĩ số'}]}/></Space>}
    {tab==='sections'&&showSectionArchive&&<Alert type="info" showIcon style={{marginBottom:12}} message="Kho lưu trữ hiển thị lớp đã hoàn thành hoặc đã hủy; các lớp này không còn nhận đăng ký."/>}
    {tab==='semesters'&&showSemesterArchive&&<Alert type="info" showIcon style={{marginBottom:12}} message="Học kỳ lưu trữ được ẩn khỏi danh sách tạo lớp và đợt đăng ký. Khi khôi phục, học kỳ quá ngày kết thúc được đưa về trạng thái Đã kết thúc; kỳ còn hạn về Đã lên kế hoạch."/>}
    <Table rowKey={(r)=>r.sectionId??r.periodId??r.semesterId??r.rateId} columns={columns as any} dataSource={tab==='sections'||tab==='semesters'?visibleRows:rows} loading={loading} scroll={{x:1400}} pagination={{pageSize:10,showSizeChanger:true}} locale={{emptyText:showSectionArchive||showSemesterArchive?'Kho lưu trữ chưa có dữ liệu.':'Chưa có dữ liệu'}} rowSelection={tab==='sections'?{type:'radio',selectedRowKeys:selectedSection?[selectedSection.sectionId]:[],onChange:(_,selectedRows)=>void selectSection((selectedRows[0] as Row)||null)}:undefined} onRow={tab==='sections'?r=>({onClick:()=>void selectSection(r)}):undefined}/>
    {tab==='sections'&&<Card size="small" title={`Lịch học${selectedSection?` — ${selectedSection.sectionCode}`:''}`} extra={selectedSection?.sectionStatus==='DRAFT'&&<Space><Button onClick={()=>{scheduleForm.resetFields();scheduleForm.setFieldsValue({dayOfWeek:2,startPeriod:1,endPeriod:3,startWeek:1,endWeek:15,weekPattern:'ALL'});setScheduleOpen(true);}}>Thêm lịch học</Button></Space>}><Table rowKey="scheduleId" dataSource={scheduleRows} pagination={false} locale={{emptyText:'Chọn lớp để xem lịch; lớp nháp có thể thêm lịch.'}} columns={[{title:'Thứ',dataIndex:'dayOfWeek',width:100,render:(v:number)=>v===8?'Chủ nhật':`Thứ ${v}`},{title:'Tiết',render:(_:unknown,r:Row)=>`${r.startPeriod}–${r.endPeriod}`,width:110},{title:'Tuần',render:(_:unknown,r:Row)=>`${r.startWeek}–${r.endWeek}`,width:110},{title:'Chu kỳ',dataIndex:'weekPattern',width:120},{title:'Phòng',dataIndex:'roomCode',width:160,render:(v:string|null)=>v||'—'},{title:'Thao tác',width:120,render:(_:unknown,r:Row)=>selectedSection?.sectionStatus==='DRAFT'?<Popconfirm title="Xóa lịch học này?" onConfirm={()=>void removeSchedule(r.scheduleId)} okText="Xóa" cancelText="Hủy"><Button danger size="small">Xóa lịch</Button></Popconfirm>:null}]}/></Card>}
    <Modal title={title} open={modalOpen} onCancel={()=>setModalOpen(false)} onOk={()=>form.submit()} okText="Lưu" cancelText="Hủy" width={720} destroyOnHidden>
      <Form form={form} layout="vertical" onFinish={submit}>
        {tab==='semesters'&&<>
          <Form.Item name="academicYear" label="Năm học (ví dụ 2026-2027)" rules={[{required:true,pattern:/^\d{4}-\d{4}$/,message:'Nhập theo định dạng YYYY-YYYY'}]}><Input placeholder="2026-2027"/></Form.Item>
          <Form.Item name="semesterName" label="Tên học kỳ" rules={[{required:true}]}><Input placeholder="Học kỳ 1"/></Form.Item>
          <Form.Item name="semesterType" label="Loại học kỳ" rules={[{required:true}]}><Select options={[{value:'MAIN_1',label:'Học kỳ 1'},{value:'MAIN_2',label:'Học kỳ 2'},{value:'SUMMER',label:'Học kỳ hè'}]}/></Form.Item>
          <Form.Item name="dates" label="Thời gian học kỳ" rules={[{required:true}]}><DatePicker.RangePicker style={{width:'100%'}} format="DD/MM/YYYY"/></Form.Item>
          <Space><Form.Item name="minCredits" label="Tín chỉ tối thiểu" initialValue={0}><InputNumber min={0} max={30}/></Form.Item><Form.Item name="maxCredits" label="Tín chỉ tối đa" initialValue={24}><InputNumber min={1} max={40}/></Form.Item></Space>
        </>}
        {tab==='periods'&&<>
          <Form.Item name="semesterId" label="Học kỳ" rules={[{required:true}]}><Select options={semesters.filter(s=>['PLANNED','OPEN','IN_PROGRESS'].includes(s.status)).map(s=>({value:s.semesterId,label:`${s.semesterName} (${s.academicYear})`}))}/></Form.Item>
          <Form.Item name="periodName" label="Tên đợt đăng ký" rules={[{required:true}]}><Input/></Form.Item><Form.Item name="phaseType" label="Giai đoạn" rules={[{required:true}]}><Select options={[{value:'PRIORITY',label:'Ưu tiên'},{value:'OPEN_ALL',label:'Toàn trường'},{value:'WITHDRAW_ONLY',label:'Chỉ rút học phần'}]}/></Form.Item>
          <Form.Item name="times" label="Thời gian bắt đầu – kết thúc" rules={[{required:true}]}><DatePicker.RangePicker showTime style={{width:'100%'}} format="DD/MM/YYYY HH:mm"/></Form.Item><Space><Form.Item name="minCredits" label="Tín chỉ tối thiểu" initialValue={0}><InputNumber min={0}/></Form.Item><Form.Item name="maxCredits" label="Tín chỉ tối đa" initialValue={24}><InputNumber min={1}/></Form.Item></Space>
        </>}
        {tab==='sections'&&<>
          <Form.Item name="semesterId" label="Học kỳ" rules={[{required:true}]}><Select options={semesters.filter(s=>['PLANNED','OPEN','IN_PROGRESS'].includes(s.status)).map(s=>({value:s.semesterId,label:`${s.semesterName} (${s.academicYear})`}))}/></Form.Item>
          <Form.Item name="subjectId" label="Học phần" rules={[{required:true}]}><Select showSearch optionFilterProp="label" options={choices.subjects?.map(x=>({value:x.id,label:x.label}))}/></Form.Item><Form.Item name="sectionCode" label="Mã lớp học phần" rules={[{required:true}]}><Input/></Form.Item>
          <Form.Item name="teacherId" label="Giảng viên"><Select allowClear options={choices.teachers?.map(x=>({value:x.id,label:x.label}))}/></Form.Item><Form.Item name="restrictedMajorId" label="Giới hạn ngành (để trống nếu mở) "><Select allowClear options={choices.majors?.map(x=>({value:x.id,label:x.label}))}/></Form.Item><Space><Form.Item name="minStudents" label="Sĩ số tối thiểu" rules={[{required:true}]}><InputNumber min={0}/></Form.Item><Form.Item name="maxStudents" label="Sĩ số tối đa" rules={[{required:true}]}><InputNumber min={1}/></Form.Item></Space>
        </>}
      </Form>
    </Modal>
    <Modal title={`Thêm lịch học${selectedSection?` — ${selectedSection.sectionCode}`:''}`} open={scheduleOpen} onCancel={()=>setScheduleOpen(false)} onOk={()=>scheduleForm.submit()} okText="Thêm lịch" cancelText="Hủy" destroyOnHidden>
      <Form form={scheduleForm} layout="vertical" onFinish={addSchedule}><Space wrap><Form.Item name="dayOfWeek" label="Thứ" rules={[{required:true}]}><Select style={{width:140}} options={[2,3,4,5,6,7,8].map(x=>({value:x,label:x===8?'Chủ nhật':`Thứ ${x}`}))}/></Form.Item><Form.Item name="startPeriod" label="Tiết bắt đầu" rules={[{required:true}]}><InputNumber min={1} max={12}/></Form.Item><Form.Item name="endPeriod" label="Tiết kết thúc" rules={[{required:true}]}><InputNumber min={1} max={12}/></Form.Item><Form.Item name="roomId" label="Phòng"><Select allowClear style={{width:220}} options={choices.rooms?.map(x=>({value:x.id,label:x.label}))}/></Form.Item></Space><Space wrap><Form.Item name="startWeek" label="Tuần bắt đầu" rules={[{required:true}]}><InputNumber min={1} max={52}/></Form.Item><Form.Item name="endWeek" label="Tuần kết thúc" rules={[{required:true}]}><InputNumber min={1} max={52}/></Form.Item><Form.Item name="weekPattern" label="Chu kỳ" rules={[{required:true}]}><Select style={{width:130}} options={[{value:'ALL',label:'Hàng tuần'},{value:'ODD',label:'Tuần lẻ'},{value:'EVEN',label:'Tuần chẵn'}]}/></Form.Item></Space></Form>
    </Modal>
    <Modal title={`Hủy lớp học phần${selectedSection?` — ${selectedSection.sectionCode}`:''}`} open={cancelOpen} onCancel={()=>setCancelOpen(false)} onOk={()=>void cancelSection()} okText="Xác nhận hủy lớp" okButtonProps={{danger:true}} cancelText="Quay lại"><Alert type="warning" showIcon style={{marginBottom:12}} message="Thao tác này giải phóng đăng ký hiện tại, hoàn lại các khoản học phí đang tính và gửi thông báo cho sinh viên."/><Input.TextArea value={cancelReason} onChange={e=>setCancelReason(e.target.value)} rows={3} maxLength={500} showCount placeholder="Nhập lý do hủy lớp"/></Modal>
  </Card>;
};
export default AcademicManagementPage;
